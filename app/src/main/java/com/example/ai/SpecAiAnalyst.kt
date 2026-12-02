package com.example.ai

import com.example.spec.SpecAnalysisResult
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SpecAiAnalyst {

    private val model by lazy {
        val config = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = ThinkingLevel.HIGH
            }
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = config,
            systemInstruction = content {
                text(
                    """
                    أنت محلل خبير للمواصفة الفنية والتنفيذية لاستخراج التكوينات الرقمية وتصنيفها (نسخة مختصرة — 22 نوفمبر 2026).
                    القواعد الملزمة:
                    1. التزم حرفيًا بسلاسل الأرقام كما هي (11 خانة تبدأ بـ 010) ولا تحذف الأصفار البادئة أبدًا.
                    2. اعتمد فقط على النتائج الفعلية المُستخرجة والمُحللة في السياق المرفق، ولا تختلق أرقامًا أو تقسيمات غير موجودة.
                    3. أجب باللغة العربية الدقيقة والواضحة، مع توضيح المسار المرجعي (P3/P4/P5) والمسار النمطي (الأنماط 1–7) والمجموعات (1–4) عند الحاجة.
                    """.trimIndent()
                )
            }
        )
    }

    fun streamAnalysisQuery(
        question: String,
        analysisResult: SpecAnalysisResult?
    ): Flow<String> {
        val contextSummary = if (analysisResult == null) {
            "لم يتم تشغيل استخراج أو تحليل على أي صفحة بعد. أجب بناءً على قواعد المواصفة الفنية فقط، أو وضّح للمستخدم كيفية فحص البيانات."
        } else {
            buildString {
                appendLine("ملخص التحليل الفعلي الحالي:")
                appendLine("المصدر: ${analysisResult.sourceDescription}")
                appendLine(analysisResult.finalSummaryLine)
                appendLine()
                appendLine("جدول الإحصاءات:")
                analysisResult.statsRows.forEach { row ->
                    appendLine("- ${row.label}: ${row.count}")
                }
                appendLine()
                appendLine("الأرقام المقبولة (${analysisResult.acceptedNumbers.size}):")
                analysisResult.acceptedNumbers.take(120).forEach { eval ->
                    val rule = eval.classificationRule
                    val ruleStr = if (rule != null) "${rule.group.order}.${rule.itemNumber} (${rule.arabicTitle})" else "-"
                    val pats = if (eval.matchedPatterns.isEmpty()) "لا يوجد" else eval.matchedPatterns.joinToString("، ") { it.displayLabel }
                    val parts = eval.allPartitions.take(6).joinToString(" | ") { it.formatted() }
                    appendLine("- ${eval.number} | ${eval.acceptancePath.arabicLabel} | $ruleStr | أنماط: [$pats] | تقسيمات (${eval.totalPartitionsCount}): $parts")
                }
                if (analysisResult.acceptedNumbers.size > 120) {
                    appendLine("... والمزيد (${analysisResult.acceptedNumbers.size - 120} رقمًا مقبولًا إضافيًا).")
                }
                appendLine()
                appendLine("المستبعدون (${analysisResult.excludedNumbers.size}):")
                appendLine(analysisResult.excludedNumbers.take(60).joinToString("، ") { it.number }.ifEmpty { "لا يوجد" })
                appendLine()
                appendLine("علاقات المجموعة الرابعة (${analysisResult.group4Relations.size}):")
                if (analysisResult.group4Relations.isEmpty()) {
                    appendLine("لا يوجد")
                } else {
                    analysisResult.group4Relations.take(50).forEach { rel ->
                        appendLine("- ${rel.type.arabicLabel}: ${rel.members.joinToString(" — ")} (الفوارق: ${rel.consecutiveDiffs.joinToString(",")})")
                    }
                }
            }
        }

        val prompt = """
            $contextSummary

            سؤال المستخدم:
            $question
        """.trimIndent()

        return model.generateContentStream(prompt).map { chunk ->
            chunk.text.orEmpty()
        }
    }

    suspend fun extractVerifiedNumbersFromParagraphs(paragraphs: List<String>): List<String> {
        if (paragraphs.isEmpty()) return emptyList()
        val sample = paragraphs.take(150).joinToString("\n")
        val prompt = """
            استخرج فقط أرقام الهاتف المصرية الصحيحة المكونة من 11 خانة حرفيًا وتبدأ بـ 010 من النصوص التالية (دون تعديل أو إضافة أو اختلاق، وتجاهل الأسعار والمعرّفات).
            أعد كل رقم في سطر مستقل بصيغة 010xxxxxxxx فقط دون أي شرح:

            $sample
        """.trimIndent()

        val response = model.generateContent(prompt)
        val text = response.text.orEmpty()
        val rx = Regex("(?<!\\d)010\\d{8}(?!\\d)")
        return rx.findAll(text).map { it.value }.toList()
    }
}
