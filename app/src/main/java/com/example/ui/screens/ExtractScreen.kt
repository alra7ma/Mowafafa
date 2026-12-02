package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.ExtractionMethod
import com.example.data.MethodCategory
import com.example.data.WebViewAsyncBridge
import com.example.data.WebViewExtractorEngine
import com.example.spec.NumberEvaluation
import com.example.ui.AppDestination
import com.example.ui.MainUiState
import com.example.ui.components.NumberEvaluationCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DualGoldAccent
import com.example.ui.theme.DualGoldContainer
import com.example.ui.theme.EmeraldAccepted
import com.example.ui.theme.EmeraldAcceptedContainer
import com.example.ui.theme.MonoDigitsFontFamily

class RetainedWebViewState(
    val webView: WebView,
    val bridge: WebViewAsyncBridge,
    val getProgress: () -> Int,
    val isLoading: () -> Boolean,
    val getLoadedUrl: () -> String,
    val reloadAndWait: suspend (clearCache: Boolean, desktopUa: Boolean, overrideUrl: String?) -> Unit
)

@Composable
fun ExtractScreen(
    uiState: MainUiState,
    retainedWebView: RetainedWebViewState,
    onUrlChange: (String) -> Unit,
    onResetDefaultUrl: () -> Unit,
    onSelectMethodCategory: (MethodCategory) -> Unit,
    onRunMethod: (ExtractionMethod) -> Unit,
    onPastedHtmlChange: (String) -> Unit,
    onProbeWebViewDom: (String?) -> Unit,
    onAnalyzePasted: () -> Unit,
    onSingleNumberChange: (String) -> Unit,
    onEvaluateSingleNumber: () -> Unit,
    onInspectNumber: (NumberEvaluation) -> Unit,
    onOpenSourceAudit: () -> Unit,
    onNavigateToDestination: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    var showBrowserPreview by remember { mutableStateOf(true) }
    var expandedBrowser by remember { mutableStateOf(false) }
    var showPasteCard by remember { mutableStateOf(false) }

    val methodsToShow = remember(uiState.selectedMethodCategory) {
        if (uiState.selectedMethodCategory == MethodCategory.ALL) {
            ExtractionMethod.entries
        } else {
            ExtractionMethod.entries.filter { it.category == uiState.selectedMethodCategory }
        }
    }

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
                .widthIn(max = 840.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeroSpecBanner(
                uiState = uiState,
                onOpenSourceAudit = onOpenSourceAudit,
                onNavigateToDestination = onNavigateToDestination
            )

            // Status Notice & Error Feedback Banner
            AnimatedVisibility(visible = uiState.extractionError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.extractionError.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            AnimatedVisibility(visible = uiState.statusNotice != null) {
                Surface(
                    color = EmeraldAcceptedContainer.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "نتيجة التنفيذ",
                                tint = EmeraldAccepted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.statusNotice.orEmpty(),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (uiState.analysisResult != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onNavigateToDestination(AppDestination.REGISTRY) }) {
                                    Text("فتح السجل المنظّم")
                                }
                                TextButton(onClick = { onNavigateToDestination(AppDestination.STATS_GROUP4) }) {
                                    Text("جدول ٢٠ بندًا")
                                }
                                TextButton(onClick = onOpenSourceAudit) {
                                    Text("تدقيق <p>")
                                }
                            }
                        }
                    }
                }
            }

            // Live Retained Browser Card (used by all WebView-based automatic methods)
            LiveTargetBrowserCard(
                targetUrl = uiState.targetUrl,
                liveParagraphCount = uiState.liveWebViewParagraphCount,
                liveCandidateCount = uiState.liveWebViewCandidateCount,
                showBrowserPreview = showBrowserPreview,
                expandedBrowser = expandedBrowser,
                retainedWebView = retainedWebView,
                onToggleShowBrowser = { showBrowserPreview = !showBrowserPreview },
                onToggleExpandBrowser = { expandedBrowser = !expandedBrowser },
                onUrlChange = onUrlChange,
                onResetDefaultUrl = onResetDefaultUrl,
                onProbeDomJson = onProbeWebViewDom
            )

            // 46 Automatic Extraction Methods Section
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "طرق الاستخراج التلقائي (${ExtractionMethod.entries.size} طريقة)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "اضغط على أي طريقة بالأسفل لتشغيلها تلقائيًا وتطبيق المواصفة الكاملة فورًا على النتائج.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(MethodCategory.entries) { category ->
                            val count = if (category == MethodCategory.ALL) {
                                ExtractionMethod.entries.size
                            } else {
                                ExtractionMethod.entries.count { it.category == category }
                            }
                            FilterChip(
                                selected = uiState.selectedMethodCategory == category,
                                onClick = { onSelectMethodCategory(category) },
                                label = { Text("${category.arabicLabel} ($count)") },
                                modifier = Modifier.testTag("method_cat_${category.name}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        methodsToShow.forEach { method ->
                            LargeExtractionMethodButton(
                                method = method,
                                isRunning = uiState.activeRunningMethod == method,
                                isAnyRunning = uiState.isExtracting,
                                lastUniqueCount = uiState.methodUniqueCounts[method],
                                onClick = { onRunMethod(method) }
                            )
                        }
                    }
                }
            }

            // Optional Manual Paste HTML Fallback Card
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.animateContentSize()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "لصق مصدر HTML يدويًا (عناصر <p>)",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        TextButton(onClick = { showPasteCard = !showPasteCard }) {
                            Text(if (showPasteCard) "إخفاء" else "فتح")
                            Icon(
                                imageVector = if (showPasteCard) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null
                            )
                        }
                    }

                    AnimatedVisibility(visible = showPasteCard) {
                        Column(modifier = Modifier.padding(top = 8.dp)) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                OutlinedTextField(
                                    value = uiState.pastedHtml,
                                    onValueChange = onPastedHtmlChange,
                                    label = { Text("HTML Source (<p>...</p>)") },
                                    placeholder = { Text("<p>01000012345</p>\n<p>01011112222</p>") },
                                    minLines = 5,
                                    maxLines = 9,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoDigitsFontFamily),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pasted_html_input")
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onAnalyzePasted,
                                enabled = !uiState.isExtracting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("analyze_pasted_html_button")
                            ) {
                                Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("تشغيل المواصفة على عناصر <p> المُلصقة")
                            }
                        }
                    }
                }
            }

            // Instant Single-Number Spec Evaluator
            SingleNumberEvaluatorCard(
                input = uiState.singleNumberInput,
                error = uiState.singleNumberError,
                result = uiState.singleNumberResult,
                onInputChange = onSingleNumberChange,
                onEvaluate = onEvaluateSingleNumber,
                onInspect = onInspectNumber
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LargeExtractionMethodButton(
    method: ExtractionMethod,
    isRunning: Boolean,
    isAnyRunning: Boolean,
    lastUniqueCount: Int?,
    onClick: () -> Unit
) {
    val isMaster = method == ExtractionMethod.MASTER_MULTI_METHOD_RUN ||
        method == ExtractionMethod.ULTIMATE_ALL_45_SWEEP
    val isAi = method == ExtractionMethod.AI_GEMINI_SEMANTIC_EXTRACTOR
    val containerColor = when {
        isMaster -> CrimsonPrimary
        isAi -> MaterialTheme.colorScheme.primaryContainer
        method.isStrictParagraphOnly -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    }
    val contentColor = when {
        isMaster -> Color.White
        isAi -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    ElevatedButton(
        onClick = onClick,
        enabled = !isAnyRunning,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.elevatedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.65f),
            disabledContentColor = contentColor.copy(alpha = 0.65f)
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .testTag("method_btn_${method.number}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isRunning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp,
                    color = if (isMaster) Color.White else MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    imageVector = when {
                        isMaster || isAi -> Icons.Default.AutoAwesome
                        method.category == MethodCategory.HTTP_DIRECT -> Icons.Default.Http
                        method.category == MethodCategory.DOM_PARAGRAPH -> Icons.Default.Language
                        else -> Icons.Default.TravelExplore
                    },
                    contentDescription = null,
                    tint = if (isMaster) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = method.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = method.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isMaster) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = when {
                        isMaster -> Color.White.copy(alpha = 0.2f)
                        isAi -> DualGoldContainer
                        method.isStrictParagraphOnly -> EmeraldAcceptedContainer
                        else -> DualGoldContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = when {
                            method == ExtractionMethod.ULTIMATE_ALL_45_SWEEP -> "أقصى دمج"
                            isMaster -> "شامل"
                            isAi -> "Gemini AI"
                            method.isStrictParagraphOnly -> "<p> حرفي"
                            else -> "تشخيصي"
                        },
                        color = when {
                            isMaster -> Color.White
                            isAi -> DualGoldAccent
                            method.isStrictParagraphOnly -> EmeraldAccepted
                            else -> DualGoldAccent
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (lastUniqueCount != null) {
                    Text(
                        text = "$lastUniqueCount فريد",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isMaster) Color.White else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun LiveTargetBrowserCard(
    targetUrl: String,
    liveParagraphCount: Int,
    liveCandidateCount: Int,
    showBrowserPreview: Boolean,
    expandedBrowser: Boolean,
    retainedWebView: RetainedWebViewState,
    onToggleShowBrowser: () -> Unit,
    onToggleExpandBrowser: () -> Unit,
    onUrlChange: (String) -> Unit,
    onResetDefaultUrl: () -> Unit,
    onProbeDomJson: (String?) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.animateContentSize()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الصفحة المستهدفة والمتصفح الحي",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onToggleShowBrowser) {
                    Text(if (showBrowserPreview) "طي المتصفح" else "إظهار المتصفح")
                    Icon(
                        imageVector = if (showBrowserPreview) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            UrlInputRow(
                url = targetUrl,
                onUrlChange = onUrlChange,
                onResetDefaultUrl = onResetDefaultUrl,
                trailingAction = {
                    Row {
                        IconButton(
                            onClick = { retainedWebView.webView.loadUrl(targetUrl.trim()) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("webview_reload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "تحديث الصفحة"
                            )
                        }
                        if (showBrowserPreview) {
                            IconButton(
                                onClick = onToggleExpandBrowser,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("webview_expand_button")
                            ) {
                                Icon(
                                    imageVector = if (expandedBrowser) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = if (expandedBrowser) "تصغير المتصفح" else "توسيع المتصفح"
                                )
                            }
                        }
                    }
                }
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "رُصد في <p>: $liveCandidateCount رقم • $liveParagraphCount فقرة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = {
                            retainedWebView.webView.evaluateJavascript(WebViewExtractorEngine.JS_IMMEDIATE_P) { rawJson ->
                                onProbeDomJson(rawJson)
                            }
                        }
                    ) {
                        Text("فحص العدّ")
                    }
                }
            }

            AnimatedVisibility(visible = showBrowserPreview) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    val browserHeight = if (expandedBrowser) 500.dp else 280.dp
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                    ) {
                        Column {
                            val progress = retainedWebView.getProgress()
                            if (retainedWebView.isLoading() || progress in 1..99) {
                                LinearProgressIndicator(
                                    progress = { (progress / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            AndroidView(
                                factory = {
                                    retainedWebView.webView.apply {
                                        setOnTouchListener { v, event ->
                                            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                            }
                                            false
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(browserHeight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSpecBanner(
    uiState: MainUiState,
    onOpenSourceAudit: () -> Unit,
    onNavigateToDestination: (AppDestination) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        CrimsonPrimary,
                        Color(0xFF7D1111),
                        Color(0xFF2D1214)
                    )
                )
            )
            .animateContentSize()
            .padding(20.dp)
    ) {
        Column {
            Surface(
                color = Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "المواصفة الفنية • ٤٦ طريقة استخراج تلقائي",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "استخراج وتصنيف أرقام Vodafone RED",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "كل طرق الاستخراج التلقائي متاحة بأزرار كبيرة مباشرة لتطبيق قواعد المستودع الـ 98 والأنماط السبعة.",
                color = Color.White.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodyMedium
            )

            uiState.analysisResult?.let { res ->
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = Color.Black.copy(alpha = 0.28f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = res.finalSummaryLine,
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onNavigateToDestination(AppDestination.REGISTRY) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = CrimsonPrimary
                                ),
                                modifier = Modifier.testTag("open_registry_quick_button")
                            ) {
                                Text("السجل (${res.acceptedNumbers.size})")
                            }
                            OutlinedButton(
                                onClick = { onNavigateToDestination(AppDestination.STATS_GROUP4) },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier.testTag("open_stats_quick_button")
                            ) {
                                Text("جدول ٢٠ بندًا")
                            }
                            IconButton(
                                onClick = onOpenSourceAudit,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "تدقيق مصدر الاستخراج",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UrlInputRow(
    url: String,
    onUrlChange: (String) -> Unit,
    onResetDefaultUrl: () -> Unit,
    trailingAction: (@Composable () -> Unit)?
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = url,
                    onValueChange = onUrlChange,
                    label = { Text("Target URL") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoDigitsFontFamily),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("target_url_input")
                )
            }
            if (trailingAction != null) {
                Spacer(modifier = Modifier.width(4.dp))
                trailingAction()
            }
        }
        TextButton(
            onClick = onResetDefaultUrl,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("استعادة رابط Vodafone RED الافتراضي")
        }
    }
}

@Composable
private fun SingleNumberEvaluatorCard(
    input: String,
    error: String?,
    result: NumberEvaluation?,
    onInputChange: (String) -> Unit,
    onEvaluate: () -> Unit,
    onInspect: (NumberEvaluation) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.animateContentSize()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "فحص رقم واحد فوري",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "اكتب أو الصق أي رقم (11 خانة تبدأ بـ 010) ليظهر التحليل تلقائيًا فور اكتمال الخانات.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = onInputChange,
                        placeholder = { Text("01011112222") },
                        trailingIcon = {
                            if (input.isNotEmpty()) {
                                IconButton(
                                    onClick = { onInputChange("") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "مسح الرقم"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onEvaluate() }),
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoDigitsFontFamily),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("single_number_input")
                    )
                }
                Button(
                    onClick = onEvaluate,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("single_number_evaluate_button")
                ) {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "فحص")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("فحص")
                }
            }

            if (error != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (result != null) {
                Spacer(modifier = Modifier.height(12.dp))
                NumberEvaluationCard(
                    evaluation = result,
                    onClick = { onInspect(result) }
                )
            }
        }
    }
}
