package com.example

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.WebViewAsyncBridge
import com.example.data.WebViewExtractorEngine
import com.example.ui.AppDestination
import com.example.ui.MainViewModel
import com.example.ui.components.NumberInspectorBottomSheet
import com.example.ui.components.SourceAuditBottomSheet
import com.example.ui.components.SpecReferenceBottomSheet
import com.example.ui.screens.AiAnalystScreen
import com.example.ui.screens.ExtractScreen
import com.example.ui.screens.RegistryScreen
import com.example.ui.screens.RetainedWebViewState
import com.example.ui.screens.StatsAndGroup4Screen
import com.example.ui.theme.RedNumbersTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModel, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            RedNumbersTheme {
                RedNumbersApp()
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedNumbersApp(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.analyzeImportedFileUri(uri)
        }
    }

    var webProgress by remember { mutableIntStateOf(0) }
    var webLoading by remember { mutableStateOf(false) }
    var webLoadedUrl by remember { mutableStateOf(uiState.targetUrl) }
    var pageFinishSignal by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }

    val retainedWebView = remember {
        val bridge = WebViewAsyncBridge()
        val wv = WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            addJavascriptInterface(bridge, WebViewExtractorEngine.BRIDGE_NAME)
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    webProgress = newProgress
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    webLoading = true
                    if (!url.isNullOrBlank()) webLoadedUrl = url
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    webLoading = false
                    if (!url.isNullOrBlank()) webLoadedUrl = url
                    pageFinishSignal?.complete(Unit)
                    pageFinishSignal = null
                    view?.evaluateJavascript(WebViewExtractorEngine.JS_IMMEDIATE_P) { rawJson ->
                        viewModel.updateLiveWebViewProbe(rawJson)
                    }
                }
            }
            loadUrl(uiState.targetUrl)
        }
        val defaultUa = wv.settings.userAgentString
        RetainedWebViewState(
            webView = wv,
            bridge = bridge,
            getProgress = { webProgress },
            isLoading = { webLoading },
            getLoadedUrl = { webLoadedUrl },
            reloadAndWait = { clearCache, desktopUa, overrideUrl ->
                val deferred = CompletableDeferred<Unit>()
                pageFinishSignal = deferred
                wv.post {
                    if (clearCache) wv.clearCache(true)
                    wv.settings.userAgentString = if (desktopUa) DESKTOP_USER_AGENT else defaultUa
                    wv.loadUrl((overrideUrl ?: viewModel.uiState.value.targetUrl).trim())
                }
                withTimeoutOrNull(14_000L) {
                    deferred.await()
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            retainedWebView.webView.destroy()
        }
    }

    if (uiState.currentDestination != AppDestination.EXTRACT) {
        BackHandler {
            viewModel.selectDestination(AppDestination.EXTRACT)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (uiState.currentDestination) {
                                AppDestination.EXTRACT -> "تصنيف أرقام Vodafone RED"
                                AppDestination.REGISTRY -> "سجل الأرقام والتقسيمات"
                                AppDestination.STATS_GROUP4 -> "الإحصاءات والمجموعة ٤"
                                AppDestination.AI_ANALYST -> "المحلل الذكي للمواصفة"
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.setShowSpecReferenceSheet(true) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_spec_reference_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = "مرجع المواصفة و98 وحدة"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(dest) },
                                icon = {
                                    Icon(
                                        imageVector = destinationIcon(dest, selected),
                                        contentDescription = dest.title
                                    )
                                },
                                label = { Text(dest.title) },
                                modifier = Modifier.testTag("nav_${dest.name}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(dest) },
                                icon = {
                                    Icon(
                                        imageVector = destinationIcon(dest, selected),
                                        contentDescription = dest.title
                                    )
                                },
                                label = { Text(dest.title) },
                                modifier = Modifier.testTag("rail_${dest.name}")
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = uiState.currentDestination,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                    },
                    label = "main_tab_transition",
                    modifier = Modifier.weight(1f)
                ) { destination ->
                    when (destination) {
                        AppDestination.EXTRACT -> {
                            ExtractScreen(
                                uiState = uiState,
                                retainedWebView = retainedWebView,
                                onUrlChange = viewModel::updateTargetUrl,
                                onResetDefaultUrl = viewModel::resetDefaultUrl,
                                onSelectMethodCategory = viewModel::selectMethodCategory,
                                onRunMethod = { method ->
                                    viewModel.runAutomaticMethod(
                                        method = method,
                                        webView = retainedWebView.webView,
                                        bridge = retainedWebView.bridge,
                                        loadedUrl = retainedWebView.getLoadedUrl(),
                                        reloadAndWait = retainedWebView.reloadAndWait,
                                        onRequireFilePicker = {
                                            filePickerLauncher.launch(
                                                arrayOf("text/html", "text/plain", "application/json", "*/*")
                                            )
                                        }
                                    )
                                },
                                onPastedHtmlChange = viewModel::updatePastedHtml,
                                onProbeWebViewDom = viewModel::updateLiveWebViewProbe,
                                onAnalyzePasted = viewModel::analyzePastedHtml,
                                onSingleNumberChange = viewModel::updateSingleNumberInput,
                                onEvaluateSingleNumber = viewModel::evaluateSingleNumberNow,
                                onInspectNumber = viewModel::inspectNumber,
                                onOpenSourceAudit = { viewModel.setShowSourceAuditSheet(true) },
                                onNavigateToDestination = viewModel::selectDestination
                            )
                        }

                        AppDestination.REGISTRY -> {
                            RegistryScreen(
                                uiState = uiState,
                                filteredNumbers = viewModel.filteredRegistryNumbers(),
                                onSelectViewMode = viewModel::selectRegistryViewMode,
                                onSearchChange = viewModel::updateRegistrySearch,
                                onSelectFilter = viewModel::selectRegistryFilter,
                                onInspectNumber = viewModel::inspectNumber
                            )
                        }

                        AppDestination.STATS_GROUP4 -> {
                            StatsAndGroup4Screen(
                                uiState = uiState,
                                onSelectSubTab = viewModel::selectStatsSubTab,
                                onInspectNumberByString = viewModel::inspectNumberByString,
                                onOpenSourceAudit = { viewModel.setShowSourceAuditSheet(true) },
                                onShowMessage = { msg ->
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            )
                        }

                        AppDestination.AI_ANALYST -> {
                            AiAnalystScreen(
                                uiState = uiState,
                                onQuestionChange = viewModel::updateAiQuestion,
                                onSubmitQuery = viewModel::submitAiQuery
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.inspectedNumber?.let { inspected ->
        NumberInspectorBottomSheet(
            evaluation = inspected,
            onDismiss = { viewModel.inspectNumber(null) }
        )
    }

    if (uiState.showSpecReferenceSheet) {
        SpecReferenceBottomSheet(
            onDismiss = { viewModel.setShowSpecReferenceSheet(false) }
        )
    }

    if (uiState.showSourceAuditSheet) {
        uiState.analysisResult?.let { res ->
            SourceAuditBottomSheet(
                trace = res.extractionTrace,
                sourceDescription = res.sourceDescription,
                onDismiss = { viewModel.setShowSourceAuditSheet(false) }
            )
        }
    }
}

private fun destinationIcon(destination: AppDestination, selected: Boolean): ImageVector {
    return when (destination) {
        AppDestination.EXTRACT -> if (selected) Icons.Filled.Language else Icons.Outlined.Language
        AppDestination.REGISTRY -> if (selected) Icons.AutoMirrored.Filled.FormatListBulleted else Icons.AutoMirrored.Outlined.FormatListBulleted
        AppDestination.STATS_GROUP4 -> if (selected) Icons.Filled.Analytics else Icons.Outlined.Analytics
        AppDestination.AI_ANALYST -> if (selected) Icons.Filled.Psychology else Icons.Outlined.Psychology
    }
}
