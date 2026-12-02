package com.example.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SpecAiAnalyst
import com.example.data.ExtractionMethod
import com.example.data.ExtractionMode
import com.example.data.HttpFetchProfile
import com.example.data.MethodCategory
import com.example.data.PageFetcher
import com.example.data.SpecDefaults
import com.example.data.SpecPreferencesRepository
import com.example.data.WebViewAsyncBridge
import com.example.data.WebViewExtractorEngine
import com.example.spec.AcceptancePath
import com.example.spec.ClassificationGroup
import com.example.spec.ExtractionTrace
import com.example.spec.HtmlParagraphExtractor
import com.example.spec.NumberEvaluation
import com.example.spec.SpecAnalysisResult
import com.example.spec.SpecAnalyzer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "MainViewModel"

enum class AppDestination(val title: String) {
    EXTRACT("الاستخراج"),
    REGISTRY("السجل"),
    STATS_GROUP4("الإحصاءات"),
    AI_ANALYST("المحلل الذكي")
}

enum class RegistryViewMode(val arabicLabel: String) {
    GROUPED("منظّم بالمجموعات"),
    FLAT("قائمة سريعة")
}

enum class StatsSubTab(val arabicLabel: String) {
    TABLE_20("جدول ٢٠ بندًا"),
    GROUP_4("المجموعة ٤"),
    REPORT_TEXT("التقرير الكامل")
}

enum class RegistryFilter(val arabicLabel: String) {
    ALL("الكل"),
    ACCEPTED("المقبولون"),
    EXCLUDED("المستبعدون"),
    REFERENCE_ONLY("مرجعي فقط"),
    PATTERN_ONLY("نمطي فقط"),
    DUAL("مزدوج"),
    GROUP_1("المجموعة ١"),
    GROUP_2("المجموعة ٢"),
    GROUP_3("المجموعة ٣")
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

data class MainUiState(
    val currentDestination: AppDestination = AppDestination.EXTRACT,
    val targetUrl: String = SpecDefaults.VODAFONE_RED_URL,
    val extractionMode: ExtractionMode = ExtractionMode.WEBVIEW_DOM,
    val selectedMethodCategory: MethodCategory = MethodCategory.ALL,
    val activeRunningMethod: ExtractionMethod? = null,
    val methodUniqueCounts: Map<ExtractionMethod, Int> = emptyMap(),
    val pastedHtml: String = "",
    val isExtracting: Boolean = false,
    val extractionError: String? = null,
    val statusNotice: String? = null,
    val liveWebViewParagraphCount: Int = 0,
    val liveWebViewCandidateCount: Int = 0,
    val analysisResult: SpecAnalysisResult? = null,
    val registryViewMode: RegistryViewMode = RegistryViewMode.GROUPED,
    val registrySearchQuery: String = "",
    val registryFilter: RegistryFilter = RegistryFilter.ALL,
    val statsSubTab: StatsSubTab = StatsSubTab.TABLE_20,
    val inspectedNumber: NumberEvaluation? = null,
    val showSpecReferenceSheet: Boolean = false,
    val showSourceAuditSheet: Boolean = false,
    val singleNumberInput: String = "",
    val singleNumberResult: NumberEvaluation? = null,
    val singleNumberError: String? = null,
    val aiQuestion: String = "",
    val aiUiState: AiUiState = AiUiState.Idle
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = SpecPreferencesRepository(application.applicationContext)
    private val pageFetcher = PageFetcher()
    private val aiAnalyst = SpecAiAnalyst()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var aiJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.targetUrl.collect { savedUrl ->
                _uiState.update { it.copy(targetUrl = savedUrl) }
            }
        }
        viewModelScope.launch {
            prefsRepo.extractionMode.collect { savedMode ->
                _uiState.update { it.copy(extractionMode = savedMode) }
            }
        }
    }

    fun selectDestination(destination: AppDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
    }

    fun selectMethodCategory(category: MethodCategory) {
        _uiState.update { it.copy(selectedMethodCategory = category) }
    }

    fun updateTargetUrl(url: String) {
        _uiState.update { it.copy(targetUrl = url, extractionError = null) }
        viewModelScope.launch {
            prefsRepo.saveTargetUrl(url)
        }
    }

    fun resetDefaultUrl() {
        updateTargetUrl(SpecDefaults.VODAFONE_RED_URL)
    }

    fun selectExtractionMode(mode: ExtractionMode) {
        _uiState.update { it.copy(extractionMode = mode, extractionError = null) }
        viewModelScope.launch {
            prefsRepo.saveExtractionMode(mode)
        }
    }

    fun updatePastedHtml(html: String) {
        _uiState.update { it.copy(pastedHtml = html, extractionError = null) }
    }

    fun updateLiveWebViewProbe(rawJsonResult: String?) {
        if (rawJsonResult.isNullOrBlank() || rawJsonResult == "null") return
        viewModelScope.launch(Dispatchers.Default) {
            val paragraphs = WebViewExtractorEngine.parseJsonStringList(rawJsonResult)
            val trace = HtmlParagraphExtractor.extractFromParagraphTexts(paragraphs)
            _uiState.update {
                it.copy(
                    liveWebViewParagraphCount = trace.sourceParagraphCount,
                    liveWebViewCandidateCount = trace.rawOccurrences.size
                )
            }
        }
    }

    fun runAutomaticMethod(
        method: ExtractionMethod,
        webView: WebView,
        bridge: WebViewAsyncBridge,
        loadedUrl: String,
        reloadAndWait: suspend (clearCache: Boolean, desktopUa: Boolean, overrideUrl: String?) -> Unit,
        onRequireFilePicker: () -> Unit
    ) {
        if (method == ExtractionMethod.SYSTEM_FILE_IMPORT) {
            onRequireFilePicker()
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExtracting = true,
                    activeRunningMethod = method,
                    extractionError = null,
                    statusNotice = null
                )
            }
            try {
                val targetUrl = _uiState.value.targetUrl.trim().ifBlank { loadedUrl }
                val trace: ExtractionTrace = when (method) {
                    ExtractionMethod.DOM_P_IMMEDIATE -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_IMMEDIATE_P
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_MUTATION_WAIT -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            scriptBuilder = WebViewExtractorEngine::jsMutationWait
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_AUTO_SCROLL -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            scriptBuilder = WebViewExtractorEngine::jsAutoScroll
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_LOAD_MORE -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            timeoutMs = 18_000L,
                            scriptBuilder = WebViewExtractorEngine::jsClickLoadMore
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_PAGINATION -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            timeoutMs = 18_000L,
                            scriptBuilder = WebViewExtractorEngine::jsAutoPagination
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_CAROUSEL_SWIPE -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            scriptBuilder = WebViewExtractorEngine::jsCarouselSwipe
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_VISIBLE_ONLY -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_VISIBLE_P_ONLY
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_HIDDEN_AND_IFRAMES -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_HIDDEN_AND_IFRAMES
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_SHADOW_DOM -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_SHADOW_DOM_P
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_NO_CACHE_RELOAD -> {
                        reloadAndWait(true, false, null)
                        delay(1_200L)
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            scriptBuilder = WebViewExtractorEngine::jsMutationWait
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_DESKTOP_UA -> {
                        reloadAndWait(false, true, null)
                        delay(1_200L)
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            scriptBuilder = WebViewExtractorEngine::jsMutationWait
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_TAB_AND_FILTER_SWEEP -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            scriptBuilder = WebViewExtractorEngine::jsTabAndFilterSweep
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.NET_FETCH_XHR_INTERCEPT -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            scriptBuilder = WebViewExtractorEngine::jsInterceptFetchXhr
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.NET_PERFORMANCE_RESOURCES -> {
                        val resourceUrls = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_PERFORMANCE_RESOURCE_URLS
                        )
                        val payloads = pageFetcher.fetchMultipleUrlsText(resourceUrls)
                        withContext(Dispatchers.Default) {
                            val lines = extractRaw010Tokens(payloads)
                            HtmlParagraphExtractor.extractFromParagraphTexts(lines)
                        }
                    }

                    ExtractionMethod.NET_EMBEDDED_HYDRATION_STATE -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_EMBEDDED_STATE
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.NET_WEB_STORAGE_CACHE -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_WEB_STORAGE
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.HTTP_MOBILE_P -> {
                        val html = pageFetcher.fetchHtml(targetUrl, HttpFetchProfile.MOBILE_CHROME).getOrThrow()
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromHtml(html)
                        }
                    }

                    ExtractionMethod.HTTP_DESKTOP_P -> {
                        val html = pageFetcher.fetchHtml(targetUrl, HttpFetchProfile.DESKTOP_CHROME).getOrThrow()
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromHtml(html)
                        }
                    }

                    ExtractionMethod.HTTP_NOCACHE_MINIMAL_P -> {
                        val html = pageFetcher.fetchHtml(targetUrl, HttpFetchProfile.MINIMAL_NOCACHE).getOrThrow()
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromHtml(html)
                        }
                    }

                    ExtractionMethod.HTTP_RAW_HTML_ALL_TAGS -> {
                        val html = pageFetcher.fetchHtml(targetUrl, HttpFetchProfile.MOBILE_CHROME).getOrThrow()
                        withContext(Dispatchers.Default) {
                            val textNodes = pageFetcher.extractAllTextNodesFromHtml(html)
                            HtmlParagraphExtractor.extractFromParagraphTexts(textNodes)
                        }
                    }

                    ExtractionMethod.HTTP_DISCOVERED_API_ENDPOINTS -> {
                        val html = pageFetcher.fetchHtml(targetUrl, HttpFetchProfile.DESKTOP_CHROME).getOrThrow()
                        val apiUrls = pageFetcher.discoverApiUrlsFromHtml(targetUrl, html)
                        val payloads = pageFetcher.fetchMultipleUrlsText(apiUrls)
                        withContext(Dispatchers.Default) {
                            val lines = extractRaw010Tokens(payloads)
                            HtmlParagraphExtractor.extractFromParagraphTexts(lines)
                        }
                    }

                    ExtractionMethod.DOM_ALL_TEXT_TREEWALKER -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_ALL_TEXT_TREEWALKER
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_ARIA_DATA_ATTRIBUTES -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_ARIA_DATA_ATTRIBUTES
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.SYSTEM_CLIPBOARD_AUTO -> {
                        val clipText = readClipboardText()
                        if (clipText.isBlank()) {
                            throw IllegalStateException("الحافظة فارغة حاليًا. انسخ نص الصفحة أو مصدر HTML ثم أعد الضغط.")
                        }
                        withContext(Dispatchers.Default) {
                            if (clipText.contains("<p", ignoreCase = true)) {
                                HtmlParagraphExtractor.extractFromHtml(clipText)
                            } else {
                                HtmlParagraphExtractor.extractFromParagraphTexts(clipText.lines())
                            }
                        }
                    }

                    ExtractionMethod.MASTER_MULTI_METHOD_RUN -> {
                        runMasterCombinedExtraction(webView, bridge, targetUrl)
                    }

                    ExtractionMethod.DOM_P_CARD_CONTAINERS -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_CARD_CONTAINERS_P
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_HEADINGS_AND_BADGES -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_HEADINGS_AND_BADGES
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_SELECT_OPTIONS_INPUTS -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_SELECT_OPTIONS_INPUTS
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_LINKS_AND_TEL_URIS -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_LINKS_AND_TEL
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_SEARCH_PREFIX_SWEEP -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            timeoutMs = 16_000L,
                            scriptBuilder = WebViewExtractorEngine::jsSearchPrefixSweep
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_ACCORDION_EXPAND -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            timeoutMs = 12_000L,
                            scriptBuilder = WebViewExtractorEngine::jsExpandAccordions
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_NORMALIZED_FORMAT_AND_ARABIC -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_NORMALIZED_ARABIC_AND_FORMAT_P
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_RENDERED_INNER_TEXT -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_BODY_INNER_TEXT
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_ARABIC_PORTAL_SWITCH -> {
                        val arabicUrl = pageFetcher.switchToArabicPortalUrl(targetUrl)
                        reloadAndWait(false, false, arabicUrl)
                        delay(1_200L)
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            scriptBuilder = WebViewExtractorEngine::jsMutationWait
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.DOM_P_TEMPLATES_AND_NOSCRIPT -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_TEMPLATES_AND_NOSCRIPT
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.NET_JSON_LD_AND_META -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_JSON_LD_AND_META
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.NET_INDEXED_DB_SCAN -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            timeoutMs = 10_000L,
                            scriptBuilder = WebViewExtractorEngine::jsIndexedDbScan
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.NET_CACHE_STORAGE_SCAN -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            timeoutMs = 10_000L,
                            scriptBuilder = WebViewExtractorEngine::jsCacheStorageScan
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.NET_COOKIES_AND_WINDOW_GLOBALS -> {
                        val list = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_COOKIES_AND_WINDOW_GLOBALS
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.HTTP_CANONICAL_NO_TRACKING_P -> {
                        val cleanUrl = pageFetcher.stripTrackingParams(targetUrl)
                        val html = pageFetcher.fetchHtml(cleanUrl, HttpFetchProfile.DESKTOP_CHROME).getOrThrow()
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromHtml(html)
                        }
                    }

                    ExtractionMethod.HTTP_SEARCH_BOT_SSR_P -> {
                        val html = pageFetcher.fetchHtml(targetUrl, HttpFetchProfile.GOOGLEBOT_SSR).getOrThrow()
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromHtml(html)
                        }
                    }

                    ExtractionMethod.HTTP_SITEMAP_AND_ROBOTS_CRAWL -> {
                        val pages = pageFetcher.fetchSitemapAndRelatedPages(targetUrl)
                        withContext(Dispatchers.Default) {
                            val merged = pages.flatMap { HtmlParagraphExtractor.extractFromHtml(it).rawOccurrences }
                            HtmlParagraphExtractor.extractFromParagraphTexts(merged)
                        }
                    }

                    ExtractionMethod.AI_GEMINI_SEMANTIC_EXTRACTOR -> {
                        val domParagraphs = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_IMMEDIATE_P
                        )
                        val bodyLines = WebViewExtractorEngine.runSyncJsonArray(
                            webView,
                            WebViewExtractorEngine.JS_BODY_INNER_TEXT
                        )
                        val combined = (domParagraphs + bodyLines).distinct()
                        val aiNumbers = withTimeout(60_000L) {
                            aiAnalyst.extractVerifiedNumbersFromParagraphs(combined)
                        }
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(aiNumbers)
                        }
                    }

                    ExtractionMethod.DOM_P_SCROLL_AND_MUTATION_SYNC -> {
                        val list = WebViewExtractorEngine.runAsyncJsonArray(
                            webView,
                            bridge,
                            timeoutMs = 18_000L,
                            scriptBuilder = WebViewExtractorEngine::jsScrollAndMutationSync
                        )
                        withContext(Dispatchers.Default) {
                            HtmlParagraphExtractor.extractFromParagraphTexts(list)
                        }
                    }

                    ExtractionMethod.ULTIMATE_ALL_45_SWEEP -> {
                        runUltimateCombinedExtraction(webView, bridge, targetUrl)
                    }

                    ExtractionMethod.SYSTEM_FILE_IMPORT -> error("Handled via file picker")
                }

                finalizeAnalysis(method, trace, loadedUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Method ${method.name} failed", e)
                _uiState.update {
                    it.copy(
                        isExtracting = false,
                        activeRunningMethod = null,
                        extractionError = "${method.title}: ${e.localizedMessage ?: "تعذّر التنفيذ"}"
                    )
                }
            }
        }
    }

    fun analyzeImportedFileUri(uri: Uri) {
        val method = ExtractionMethod.SYSTEM_FILE_IMPORT
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExtracting = true,
                    activeRunningMethod = method,
                    extractionError = null,
                    statusNotice = null
                )
            }
            try {
                val content = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()
                        ?.use { it.readText() }.orEmpty()
                }
                if (content.isBlank()) {
                    throw IllegalStateException("الملف المختار فارغ.")
                }
                val trace = withContext(Dispatchers.Default) {
                    if (content.contains("<p", ignoreCase = true)) {
                        HtmlParagraphExtractor.extractFromHtml(content)
                    } else {
                        HtmlParagraphExtractor.extractFromParagraphTexts(content.lines())
                    }
                }
                finalizeAnalysis(method, trace, uri.lastPathSegment ?: "ملف محلي")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "File import failed", e)
                _uiState.update {
                    it.copy(
                        isExtracting = false,
                        activeRunningMethod = null,
                        extractionError = "${method.title}: ${e.localizedMessage ?: "تعذّر قراءة الملف"}"
                    )
                }
            }
        }
    }

    fun analyzePastedHtml() {
        val rawInput = _uiState.value.pastedHtml
        if (rawInput.isBlank()) {
            _uiState.update { it.copy(extractionError = "ألصق كود HTML أو وسوم <p> أولًا.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isExtracting = true, extractionError = null, statusNotice = null) }
            try {
                val result = withContext(Dispatchers.Default) {
                    val trace = HtmlParagraphExtractor.extractFromHtml(rawInput)
                    SpecAnalyzer.analyze(trace, "مصدر HTML مُلصق (عناصر <p> فقط)")
                }
                val notice = if (result.extractionTrace.sourceParagraphCount == 0) {
                    "لم يتم العثور على وسوم <p>...</p> في النص المُلصق. تذكّر أن المواصفة تحظر الاستخراج من خارج عناصر <p>."
                } else {
                    "تم فحص ${result.extractionTrace.sourceParagraphCount} عنصر <p> واستخراج ${result.extractionTrace.uniqueNumbers.size} رقمًا فريدًا."
                }
                _uiState.update {
                    it.copy(
                        isExtracting = false,
                        analysisResult = result,
                        statusNotice = notice
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Pasted HTML analysis failed", e)
                _uiState.update {
                    it.copy(
                        isExtracting = false,
                        extractionError = e.localizedMessage ?: "تعذّر تحليل النص المُلصق."
                    )
                }
            }
        }
    }

    private suspend fun runMasterCombinedExtraction(
        webView: WebView,
        bridge: WebViewAsyncBridge,
        targetUrl: String
    ): ExtractionTrace {
        val allParagraphTexts = mutableListOf<String>()

        // 1. Auto-scroll + <p>
        runCatching {
            WebViewExtractorEngine.runAsyncJsonArray(webView, bridge, 12_000L, WebViewExtractorEngine::jsAutoScroll)
        }.getOrNull()?.let { allParagraphTexts.addAll(it) }

        // 2. Shadow DOM <p>
        runCatching {
            WebViewExtractorEngine.runSyncJsonArray(webView, WebViewExtractorEngine.JS_SHADOW_DOM_P)
        }.getOrNull()?.let { allParagraphTexts.addAll(it) }

        // 3. Hidden & iframes <p>
        runCatching {
            WebViewExtractorEngine.runSyncJsonArray(webView, WebViewExtractorEngine.JS_HIDDEN_AND_IFRAMES)
        }.getOrNull()?.let { allParagraphTexts.addAll(it) }

        // 4. Embedded hydration state & Web storage
        runCatching {
            WebViewExtractorEngine.runSyncJsonArray(webView, WebViewExtractorEngine.JS_EMBEDDED_STATE)
        }.getOrNull()?.let { allParagraphTexts.addAll(it) }

        runCatching {
            WebViewExtractorEngine.runSyncJsonArray(webView, WebViewExtractorEngine.JS_WEB_STORAGE)
        }.getOrNull()?.let { allParagraphTexts.addAll(it) }

        // 5. Performance API JSON resources
        val resourceUrls = runCatching {
            WebViewExtractorEngine.runSyncJsonArray(webView, WebViewExtractorEngine.JS_PERFORMANCE_RESOURCE_URLS)
        }.getOrDefault(emptyList())
        if (resourceUrls.isNotEmpty()) {
            val apiPayloads = pageFetcher.fetchMultipleUrlsText(resourceUrls)
            allParagraphTexts.addAll(extractRaw010Tokens(apiPayloads))
        }

        // 6. Direct HTTP <p>
        pageFetcher.fetchHtml(targetUrl, HttpFetchProfile.DESKTOP_CHROME).onSuccess { html ->
            val httpTrace = HtmlParagraphExtractor.extractFromHtml(html)
            allParagraphTexts.addAll(httpTrace.rawOccurrences)
        }

        return withContext(Dispatchers.Default) {
            HtmlParagraphExtractor.extractFromParagraphTexts(allParagraphTexts)
        }
    }

    private suspend fun runUltimateCombinedExtraction(
        webView: WebView,
        bridge: WebViewAsyncBridge,
        targetUrl: String
    ): ExtractionTrace {
        val allParagraphTexts = mutableListOf<String>()

        runCatching {
            WebViewExtractorEngine.runAsyncJsonArray(webView, bridge, 16_000L, WebViewExtractorEngine::jsScrollAndMutationSync)
        }.getOrNull()?.let { allParagraphTexts.addAll(it) }

        runCatching {
            WebViewExtractorEngine.runAsyncJsonArray(webView, bridge, 10_000L, WebViewExtractorEngine::jsExpandAccordions)
        }.getOrNull()?.let { allParagraphTexts.addAll(it) }

        listOf(
            WebViewExtractorEngine.JS_CARD_CONTAINERS_P,
            WebViewExtractorEngine.JS_SHADOW_DOM_P,
            WebViewExtractorEngine.JS_HIDDEN_AND_IFRAMES,
            WebViewExtractorEngine.JS_TEMPLATES_AND_NOSCRIPT,
            WebViewExtractorEngine.JS_EMBEDDED_STATE,
            WebViewExtractorEngine.JS_WEB_STORAGE,
            WebViewExtractorEngine.JS_COOKIES_AND_WINDOW_GLOBALS,
            WebViewExtractorEngine.JS_JSON_LD_AND_META
        ).forEach { js ->
            runCatching {
                WebViewExtractorEngine.runSyncJsonArray(webView, js)
            }.getOrNull()?.let { allParagraphTexts.addAll(it) }
        }

        val resourceUrls = runCatching {
            WebViewExtractorEngine.runSyncJsonArray(webView, WebViewExtractorEngine.JS_PERFORMANCE_RESOURCE_URLS)
        }.getOrDefault(emptyList())
        if (resourceUrls.isNotEmpty()) {
            val apiPayloads = pageFetcher.fetchMultipleUrlsText(resourceUrls)
            allParagraphTexts.addAll(extractRaw010Tokens(apiPayloads))
        }

        val cleanUrl = pageFetcher.stripTrackingParams(targetUrl)
        listOf(
            targetUrl to HttpFetchProfile.GOOGLEBOT_SSR,
            targetUrl to HttpFetchProfile.DESKTOP_CHROME,
            cleanUrl to HttpFetchProfile.MOBILE_CHROME
        ).distinct().forEach { (url, profile) ->
            pageFetcher.fetchHtml(url, profile).onSuccess { html ->
                val httpTrace = HtmlParagraphExtractor.extractFromHtml(html)
                allParagraphTexts.addAll(httpTrace.rawOccurrences)
            }
        }

        return withContext(Dispatchers.Default) {
            HtmlParagraphExtractor.extractFromParagraphTexts(allParagraphTexts)
        }
    }

    private suspend fun finalizeAnalysis(
        method: ExtractionMethod,
        trace: ExtractionTrace,
        sourceLabel: String
    ) {
        val result = withContext(Dispatchers.Default) {
            SpecAnalyzer.analyze(trace, "${method.title} — $sourceLabel")
        }

        val notice = if (result.extractionTrace.rawOccurrences.isEmpty()) {
            "${method.title}: تم فحص ${trace.sourceParagraphCount} عنصر ولم يتم العثور على أرقام 010 مطابقة في هذه الطريقة. جرّب طريقة أخرى مثل التمرير التلقائي أو اعتراض fetch/XHR أو جلب HTTP."
        } else {
            "${method.title}: تم استخراج ${trace.rawOccurrences.size} ظهورًا خامًا (${trace.uniqueNumbers.size} فريدًا) وقبول ${result.acceptedNumbers.size} رقمًا."
        }

        _uiState.update { current ->
            val updatedMap = current.methodUniqueCounts.toMutableMap().apply {
                this[method] = trace.uniqueNumbers.size
            }
            current.copy(
                isExtracting = false,
                activeRunningMethod = null,
                methodUniqueCounts = updatedMap,
                analysisResult = result,
                statusNotice = notice,
                extractionError = null
            )
        }
    }

    private fun extractRaw010Tokens(payloads: List<String>): List<String> {
        val rx = Regex("(?<!\\d)010\\d{8}(?!\\d)")
        val tokens = mutableListOf<String>()
        for (body in payloads) {
            for (m in rx.findAll(body)) {
                tokens.add(m.value)
            }
        }
        return tokens
    }

    private fun readClipboardText(): String {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(getApplication()).toString()
    }

    fun updateSingleNumberInput(input: String) {
        val digitsOnly = input.filter { it.isDigit() }.take(11)
        if (digitsOnly.length == 11) {
            if (digitsOnly.startsWith("010")) {
                val evaluated = SpecAnalyzer.evaluateSingleNumber(digitsOnly)
                _uiState.update {
                    it.copy(
                        singleNumberInput = digitsOnly,
                        singleNumberResult = evaluated,
                        singleNumberError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        singleNumberInput = digitsOnly,
                        singleNumberResult = null,
                        singleNumberError = "الرقم يجب أن يبدأ بـ 010 (11 خانة رقمية)."
                    )
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    singleNumberInput = digitsOnly,
                    singleNumberError = null,
                    singleNumberResult = null
                )
            }
        }
    }

    fun evaluateSingleNumberNow() {
        val candidate = _uiState.value.singleNumberInput.trim()
        if (candidate.length != 11 || !candidate.startsWith("010")) {
            _uiState.update {
                it.copy(
                    singleNumberError = "يجب أن يتكون الرقم من 11 خانة رقمية بالضبط ويبدأ بـ 010.",
                    singleNumberResult = null
                )
            }
            return
        }
        val evaluated = SpecAnalyzer.evaluateSingleNumber(candidate)
        _uiState.update {
            it.copy(
                singleNumberResult = evaluated,
                singleNumberError = null
            )
        }
    }

    fun selectRegistryViewMode(mode: RegistryViewMode) {
        _uiState.update { it.copy(registryViewMode = mode) }
    }

    fun updateRegistrySearch(query: String) {
        _uiState.update { it.copy(registrySearchQuery = query) }
    }

    fun selectRegistryFilter(filter: RegistryFilter) {
        _uiState.update { it.copy(registryFilter = filter) }
    }

    fun selectStatsSubTab(tab: StatsSubTab) {
        _uiState.update { it.copy(statsSubTab = tab) }
    }

    fun inspectNumber(evaluation: NumberEvaluation?) {
        _uiState.update { it.copy(inspectedNumber = evaluation) }
    }

    fun inspectNumberByString(numberString: String) {
        val existing = _uiState.value.analysisResult?.evaluations?.firstOrNull { it.number == numberString }
            ?: SpecAnalyzer.evaluateSingleNumber(numberString)
        _uiState.update { it.copy(inspectedNumber = existing) }
    }

    fun setShowSpecReferenceSheet(show: Boolean) {
        _uiState.update { it.copy(showSpecReferenceSheet = show) }
    }

    fun setShowSourceAuditSheet(show: Boolean) {
        _uiState.update { it.copy(showSourceAuditSheet = show) }
    }

    fun updateAiQuestion(question: String) {
        _uiState.update { it.copy(aiQuestion = question) }
    }

    fun submitAiQuery(presetQuestion: String? = null) {
        val question = (presetQuestion ?: _uiState.value.aiQuestion).trim()
        if (question.isEmpty()) return

        if (presetQuestion != null) {
            _uiState.update { it.copy(aiQuestion = presetQuestion) }
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _uiState.update { it.copy(aiUiState = AiUiState.Loading) }
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    aiAnalyst.streamAnalysisQuery(
                        question = question,
                        analysisResult = _uiState.value.analysisResult
                    ).collect { chunkText ->
                        accumulated.append(chunkText)
                        _uiState.update { it.copy(aiUiState = AiUiState.Streaming(accumulated.toString())) }
                    }
                }
                val finalText = accumulated.toString().trim()
                if (finalText.isNotEmpty()) {
                    _uiState.update { it.copy(aiUiState = AiUiState.Success(finalText)) }
                } else {
                    _uiState.update {
                        it.copy(aiUiState = AiUiState.Error("أعاد النموذج استجابة فارغة. حاول صياغة سؤال آخر."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI thinking query timed out", e)
                _uiState.update {
                    it.copy(
                        aiUiState = AiUiState.Error("انتهت مهلة التحليل العميق (60 ثانية). يُرجى المحاولة مجددًا.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                _uiState.update {
                    it.copy(
                        aiUiState = AiUiState.Error(
                            e.localizedMessage ?: "تعذّر الاتصال بخدمة التحليل الذكي."
                        )
                    )
                }
            }
        }
    }

    fun filteredRegistryNumbers(): List<NumberEvaluation> {
        val result = _uiState.value.analysisResult ?: return emptyList()
        val query = _uiState.value.registrySearchQuery.trim()
        val filter = _uiState.value.registryFilter

        return result.evaluations.filter { eval ->
            val matchesFilter = when (filter) {
                RegistryFilter.ALL -> true
                RegistryFilter.ACCEPTED -> eval.isAccepted
                RegistryFilter.EXCLUDED -> !eval.isAccepted
                RegistryFilter.REFERENCE_ONLY -> eval.acceptancePath == AcceptancePath.REFERENCE_ONLY
                RegistryFilter.PATTERN_ONLY -> eval.acceptancePath == AcceptancePath.PATTERN_ONLY
                RegistryFilter.DUAL -> eval.acceptancePath == AcceptancePath.DUAL
                RegistryFilter.GROUP_1 -> eval.classificationRule?.group == ClassificationGroup.GROUP_1
                RegistryFilter.GROUP_2 -> eval.classificationRule?.group == ClassificationGroup.GROUP_2
                RegistryFilter.GROUP_3 -> eval.classificationRule?.group == ClassificationGroup.GROUP_3
            }
            val matchesQuery = query.isEmpty() || eval.number.contains(query)
            matchesFilter && matchesQuery
        }
    }
}
