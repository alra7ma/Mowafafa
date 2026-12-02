package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.spec.ClassificationGroup
import com.example.spec.ClassificationRule
import com.example.spec.NumberEvaluation
import com.example.ui.MainUiState
import com.example.ui.RegistryFilter
import com.example.ui.RegistryViewMode
import com.example.ui.components.NumberEvaluationCard
import com.example.ui.theme.MonoDigitsFontFamily

@Composable
fun RegistryScreen(
    uiState: MainUiState,
    filteredNumbers: List<NumberEvaluation>,
    onSelectViewMode: (RegistryViewMode) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (RegistryFilter) -> Unit,
    onInspectNumber: (NumberEvaluation) -> Unit,
    modifier: Modifier = Modifier
) {
    val result = uiState.analysisResult
    if (result == null) {
        EmptyRegistryState(modifier = modifier)
        return
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RegistryViewMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = uiState.registryViewMode == mode,
                            onClick = { onSelectViewMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = RegistryViewMode.entries.size
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (mode == RegistryViewMode.GROUPED) {
                                        Icons.Default.AccountTree
                                    } else {
                                        Icons.Default.ViewList
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("registry_mode_${mode.name}")
                        ) {
                            Text(mode.arabicLabel)
                        }
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = uiState.registrySearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search 010...") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = "بحث")
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoDigitsFontFamily),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("registry_search_input")
                    )
                }

                if (uiState.registryViewMode == RegistryViewMode.FLAT) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(RegistryFilter.entries) { filter ->
                            FilterChip(
                                selected = uiState.registryFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(filter.arabicLabel) },
                                modifier = Modifier.testTag("registry_filter_${filter.name}")
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = uiState.registryViewMode,
                label = "registry_view_mode_transition",
                modifier = Modifier.fillMaxSize()
            ) { mode ->
                when (mode) {
                    RegistryViewMode.GROUPED -> {
                        GroupedRegistryList(
                            evaluations = result.evaluations,
                            searchQuery = uiState.registrySearchQuery.trim(),
                            onInspectNumber = onInspectNumber
                        )
                    }

                    RegistryViewMode.FLAT -> {
                        if (filteredNumbers.isEmpty()) {
                            EmptyFilterState()
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = filteredNumbers,
                                    key = { it.number }
                                ) { evaluation ->
                                    NumberEvaluationCard(
                                        evaluation = evaluation,
                                        onClick = { onInspectNumber(evaluation) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupedRegistryList(
    evaluations: List<NumberEvaluation>,
    searchQuery: String,
    onInspectNumber: (NumberEvaluation) -> Unit
) {
    val queryFiltered = remember(evaluations, searchQuery) {
        if (searchQuery.isEmpty()) evaluations else evaluations.filter { it.number.contains(searchQuery) }
    }

    if (queryFiltered.isEmpty()) {
        EmptyFilterState()
        return
    }

    val accepted = remember(queryFiltered) { queryFiltered.filter { it.isAccepted } }
    val excluded = remember(queryFiltered) { queryFiltered.filterNot { it.isAccepted } }
    val collapsedRules = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        ClassificationGroup.entries.sortedBy { it.order }.forEach { group ->
            val groupMembers = accepted.filter { it.classificationRule?.group == group }
            if (groupMembers.isNotEmpty()) {
                item(key = "group_header_${group.name}") {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = group.arabicTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${groupMembers.size} رقم • ${groupMembers.sumOf { it.totalPartitionsCount }} تقسيم",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                val rulesInGroup = ClassificationRule.entries
                    .filter { it.group == group }
                    .sortedBy { it.itemNumber }

                rulesInGroup.forEach { rule ->
                    val ruleMembers = groupMembers
                        .filter { it.classificationRule == rule }
                        .sortedBy { it.firstAppearanceIndex }

                    if (ruleMembers.isNotEmpty()) {
                        val ruleKey = rule.name
                        val isExpanded = collapsedRules[ruleKey] ?: true
                        val partitionSum = ruleMembers.sumOf { it.totalPartitionsCount }

                        item(key = "rule_section_$ruleKey") {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clickable { collapsedRules[ruleKey] = !isExpanded }
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "البند ${rule.group.order}.${rule.itemNumber}: ${rule.arabicTitle}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (partitionSum > 0) {
                                                    "${ruleMembers.size} رقمًا • $partitionSum تقسيمًا مرجعيًا"
                                                } else {
                                                    "${ruleMembers.size} رقمًا (مسار نمطي)"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "طي البند" else "توسيع البند"
                                        )
                                    }

                                    AnimatedVisibility(visible = isExpanded) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(top = 8.dp)
                                        ) {
                                            ruleMembers.forEach { eval ->
                                                NumberEvaluationCard(
                                                    evaluation = eval,
                                                    showRuleLine = false,
                                                    onClick = { onInspectNumber(eval) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (excluded.isNotEmpty()) {
            val excludedExpanded = collapsedRules["EXCLUDED"] ?: false
            item(key = "excluded_section") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { collapsedRules["EXCLUDED"] = !excludedExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "الأرقام المستبعدة (${excluded.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Icon(
                                imageVector = if (excludedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "تبديل المستبعدين",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        AnimatedVisibility(visible = excludedExpanded) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                excluded.forEach { eval ->
                                    NumberEvaluationCard(
                                        evaluation = eval,
                                        showRuleLine = false,
                                        onClick = { onInspectNumber(eval) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFilterState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "لا توجد أرقام مطابقة لمعايير البحث والتصفية الحالية.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EmptyRegistryState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.FormatListNumbered,
                contentDescription = "سجل فارغ",
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = "لم يتم تشغيل الاستخراج بعد",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "انتقل إلى تبويب الاستخراج لاستخراج الأرقام من عناصر <p> في صفحة Vodafone RED أو لصق مصدر HTML.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
