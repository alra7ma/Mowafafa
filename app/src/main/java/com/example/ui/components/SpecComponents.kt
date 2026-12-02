package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spec.AcceptancePath
import com.example.spec.ClassificationGroup
import com.example.spec.ClassificationRule
import com.example.spec.ExtractionTrace
import com.example.spec.NumberEvaluation
import com.example.spec.Partition
import com.example.spec.PatternType
import com.example.spec.ReferenceRepository
import com.example.spec.UnitCategory
import com.example.ui.theme.DualGoldAccent
import com.example.ui.theme.DualGoldContainer
import com.example.ui.theme.EmeraldAccepted
import com.example.ui.theme.EmeraldAcceptedContainer
import com.example.ui.theme.MonoDigitsFontFamily
import com.example.ui.theme.PatternIndigoAccent
import com.example.ui.theme.PatternIndigoContainer

@Composable
fun LtrMonoText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSizeSp: Int = 16,
    fontWeight: FontWeight = FontWeight.Bold
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            fontFamily = MonoDigitsFontFamily,
            fontSize = fontSizeSp.sp,
            fontWeight = fontWeight
        )
    }
}

@Composable
fun AcceptanceBadge(acceptancePath: AcceptancePath) {
    val (bg, fg) = when (acceptancePath) {
        AcceptancePath.DUAL -> DualGoldContainer to DualGoldAccent
        AcceptancePath.REFERENCE_ONLY -> EmeraldAcceptedContainer to EmeraldAccepted
        AcceptancePath.PATTERN_ONLY -> PatternIndigoContainer to PatternIndigoAccent
        AcceptancePath.EXCLUDED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = acceptancePath.arabicLabel,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun NumberEvaluationCard(
    evaluation: NumberEvaluation,
    onClick: () -> Unit,
    showRuleLine: Boolean = true,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("number_card_${evaluation.number}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    LtrMonoText(
                        text = evaluation.number,
                        fontSizeSp = 19,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "الظهور #${evaluation.firstAppearanceIndex + 1} • التكرار: ${evaluation.occurrenceCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AcceptanceBadge(evaluation.acceptancePath)
            }

            if (showRuleLine) {
                Spacer(modifier = Modifier.height(8.dp))
                val rule = evaluation.classificationRule
                if (rule != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${rule.group.arabicTitle} — البند ${rule.group.order}.${rule.itemNumber}: ${rule.arabicTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                } else {
                    Text(
                        text = "مستبعد: فشل في المسار المرجعي والنمطي معًا.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            val previewPartitions = evaluation.allPartitions.take(2)
            if (previewPartitions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    previewPartitions.forEach { partition ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LtrMonoText(
                                    text = partition.formatted(),
                                    fontSizeSp = 13,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${partition.unitCount} وحدات",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (evaluation.totalPartitionsCount > 2) {
                        Text(
                            text = "اضغط لعرض كل التقسيمات (${evaluation.totalPartitionsCount}) وتفاصيل الفحص",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else if (evaluation.matchedPatterns.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = evaluation.matchedPatterns.joinToString(" • ") { it.displayLabel },
                    style = MaterialTheme.typography.labelSmall,
                    color = PatternIndigoAccent
                )
            }
        }
    }
}

@Composable
private fun DigitIndexRuler(number: String) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            number.forEachIndexed { index, ch ->
                val isPrefix = index < 3
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = if (isPrefix) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = RoundedCornerShape(6.dp),
                        border = if (isPrefix) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = ch.toString(),
                            fontFamily = MonoDigitsFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (isPrefix) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${index + 1}",
                        fontFamily = MonoDigitsFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NumberInspectorBottomSheet(
    evaluation: NumberEvaluation,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "التحليل الحرفي الكامل للرقم",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LtrMonoText(
                        text = evaluation.number,
                        fontSizeSp = 24,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AcceptanceBadge(evaluation.acceptancePath)
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق نافذة التفاصيل"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            DigitIndexRuler(evaluation.number)
            Spacer(modifier = Modifier.height(12.dp))

            evaluation.classificationRule?.let { primaryRule ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "البند المعتمد أولًا (التصنيف الوحيد)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${primaryRule.group.arabicTitle} • البند ${primaryRule.group.order}.${primaryRule.itemNumber}: ${primaryRule.arabicTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        val secondaryRules = evaluation.matchingRulesInPriorityOrder.drop(1)
                        if (secondaryRules.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "شروط لاحقة منطبقة (لا تغيّر التصنيف الأول):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            secondaryRules.forEach { sec ->
                                Text(
                                    text = "• ${sec.group.order}.${sec.itemNumber} ${sec.arabicTitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Text(
                text = "المسار المرجعي (P₃ = ${evaluation.p3.size} • P₄ = ${evaluation.p4.size} • P₅ = ${evaluation.p5.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (evaluation.allPartitions.isEmpty()) {
                Text(
                    text = "لا يوجد أي تقسيم مرجعي صحيح من 3 أو 4 أو 5 وحدات من المستودع R.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                PartitionGroupList("تقسيمات ثلاثية P₃(S)", evaluation.p3)
                PartitionGroupList("تقسيمات رباعية P₄(S)", evaluation.p4)
                PartitionGroupList("تقسيمات خماسية P₅(S)", evaluation.p5)
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "المسار النمطي المستقل (الأنماط 1–7)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            PatternType.entries.forEach { pattern ->
                val matched = pattern in evaluation.matchedPatterns
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (matched) Icons.Default.CheckCircle else Icons.Outlined.Block,
                        contentDescription = if (matched) "مطابق" else "غير مطابق",
                        tint = if (matched) EmeraldAccepted else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = pattern.displayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (matched) FontWeight.Bold else FontWeight.Normal,
                        color = if (matched) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {},
                    label = { Text("أول ظهور: #${evaluation.firstAppearanceIndex + 1}") }
                )
                AssistChip(
                    onClick = {},
                    label = { Text("الظهورات الخام: ${evaluation.occurrenceCount}") }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpecReferenceBottomSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "المرجع التنفيذي للمواصفة",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "نسخة 22 نوفمبر 2026 • 98 وحدة مرجعية • 7 أنماط • 4 مجموعات",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "إغلاق المرجع")
                }
            }

            Text(
                text = "المستودع المرجعي R (${ReferenceRepository.allUnits.size} وحدة)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            UnitCategory.entries.forEach { category ->
                val units = ReferenceRepository.allUnits.filter { it.category == category }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${category.arabicLabel} (${units.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                units.forEach { u ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = u.value,
                                            fontFamily = MonoDigitsFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "ترتيب أولوية المجموعات 1–3",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            ClassificationGroup.entries.forEach { grp ->
                val rules = ClassificationRule.entries.filter { it.group == grp }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = grp.arabicTitle, style = MaterialTheme.typography.titleSmall)
                        rules.forEach { r ->
                            Text(
                                text = "${r.group.order}.${r.itemNumber}  ${r.arabicTitle}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceAuditBottomSheet(
    trace: ExtractionTrace,
    sourceDescription: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = EmeraldAccepted
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تدقيق الاستخراج من <p>",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "إغلاق تدقيق المصدر")
                }
            }

            Surface(
                color = EmeraldAcceptedContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "المصدر: $sourceDescription",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "عناصر <p> المفحوصة: ${trace.sourceParagraphCount} • الظهورات الخام: ${trace.rawOccurrences.size} • الفريدة: ${trace.uniqueNumbers.size}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "الالتزام: تم تجاهل aria-label و id و GUID والنصوص خارج <p> بالكامل.",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldAccepted
                    )
                }
            }

            if (trace.matchedParagraphRecords.isEmpty()) {
                Text(
                    text = "لم تتطابق أي فقرات <p> مع صيغة 010xxxxxxxx.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                trace.matchedParagraphRecords.forEach { rec ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "عنصر <p> #${rec.paragraphIndex} → ${rec.extractedNumbers.joinToString("، ")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LtrMonoText(
                                text = rec.paragraphText,
                                fontSizeSp = 12,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartitionGroupList(title: String, partitions: List<Partition>) {
    if (partitions.isEmpty()) return
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "$title (${partitions.size})",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        partitions.forEach { partition ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    LtrMonoText(
                        text = partition.formatted(),
                        fontSizeSp = 14,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        partition.units.forEach { unit ->
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${unit.value} (${unit.category.arabicLabel})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
