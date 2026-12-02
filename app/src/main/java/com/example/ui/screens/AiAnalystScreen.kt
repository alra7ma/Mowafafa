package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.AiUiState
import com.example.ui.MainUiState

private val presetAnalyticalQuestions = listOf(
    "حلل أسباب تصنيف الأرقام المقبولة وتوزيعها عبر المجموعات 1–3",
    "راجع علاقات المجموعة الرابعة واشرح الفوارق الحسابية المكتشفة",
    "ما أبرز الأنماط المستقلة (1–7) التي ظهرت مع تقسيمات مرجعية؟",
    "وضّح لماذا استُبعدت الأرقام المرفوضة وما أقرب قاعدة كانت تنقصها"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAnalystScreen(
    uiState: MainUiState,
    onQuestionChange: (String) -> Unit,
    onSubmitQuery: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 820.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = "تحليل ذكي عميق",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "محلل الأرقام والمواصفة (التفكير العميق)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (uiState.analysisResult == null) {
                                "يمكنك طرح أسئلة عن قواعد المواصفة الآن، أو استخراج صفحة أولًا لتحليل أرقامها."
                            } else {
                                "متصل بنتائج التحليل الحالية (${uiState.analysisResult.acceptedNumbers.size} رقمًا مقبولًا)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = "استفسارات تحليلية سريعة",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetAnalyticalQuestions.forEachIndexed { idx, q ->
                    AssistChip(
                        onClick = { onSubmitQuery(q) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(q, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("ai_preset_chip_$idx")
                    )
                }
            }

            OutlinedTextField(
                value = uiState.aiQuestion,
                onValueChange = onQuestionChange,
                label = { Text("اكتب سؤالك التحليلي المعقد حول الأرقام أو المواصفة") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_question_input")
            )

            Button(
                onClick = { onSubmitQuery(null) },
                enabled = uiState.aiQuestion.isNotBlank() && uiState.aiUiState !is AiUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ai_submit_button")
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال")
                Spacer(modifier = Modifier.width(8.dp))
                Text("تحليل بالذكاء الاصطناعي العميق")
            }

            when (val aiState = uiState.aiUiState) {
                AiUiState.Idle -> Unit
                AiUiState.Loading -> {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "جارٍ التفكير العميق ومراجعة التكوينات...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                is AiUiState.Streaming -> {
                    AiResponseCard(title = "جارٍ استكمال التحليل...", body = aiState.text)
                }
                is AiUiState.Success -> {
                    AiResponseCard(title = "نتيجة التحليل العميق", body = aiState.text)
                }
                is AiUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AiResponseCard(title: String, body: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_response_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
