package com.example.data

enum class MethodCategory(val arabicLabel: String) {
    ALL("الكل"),
    DOM_PARAGRAPH("عناصر <p> الحية"),
    NETWORK_STATE("الشبكة وحالة SPA"),
    HTTP_DIRECT("جلب HTTP مباشر"),
    DIAGNOSTIC_SYSTEM("مسح شامل ومصادر الجهاز")
}

enum class ExtractionMethod(
    val number: Int,
    val title: String,
    val subtitle: String,
    val category: MethodCategory,
    val isStrictParagraphOnly: Boolean
) {
    DOM_P_IMMEDIATE(
        1,
        "١. استخراج <p> الفوري من DOM الحالي",
        "قراءة جميع عناصر <p> الظاهرة والمحمّلة حاليًا في الصفحة",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_MUTATION_WAIT(
        2,
        "٢. الانتظار الذكي لاكتمال <p> (MutationObserver)",
        "مراقبة تغيّرات DOM تلقائيًا حتى تستقر فقرات <p> ثم استخراجها",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_AUTO_SCROLL(
        3,
        "٣. التمرير التلقائي الشامل + استخراج <p>",
        "تمرير الصفحة لأسفل تدريجيًا لتحفيز التحميل الكسول وجمع <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_LOAD_MORE(
        4,
        "٤. الضغط التلقائي على «عرض المزيد» + <p>",
        "البحث عن أزرار Show More / عرض المزيد والنقر عليها تلقائيًا ثم استخراج <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_PAGINATION(
        5,
        "٥. تقليب الصفحات التلقائي (Pagination) + <p>",
        "التنقل التلقائي عبر أزرار الصفحات التالية ودمج عناصر <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_CAROUSEL_SWIPE(
        6,
        "٦. تمرير السلايدرات والمنزلقات الأفقية + <p>",
        "تحريك جميع الكاروسيلات الأفقية لإظهار البطاقات المخفية واستخراج <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_VISIBLE_ONLY(
        7,
        "٧. استخراج <p> المرئية فقط على الشاشة",
        "تصفية عناصر <p> ذات الأبعاد المرئية الفعلية واستخراج أرقامها",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_HIDDEN_AND_IFRAMES(
        8,
        "٨. استخراج <p> المخفية وإطارات <iframe>",
        "فحص فقرات <p> المخفية بالـ CSS مع إطارات iframe المتاحة",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_SHADOW_DOM(
        9,
        "٩. استخراج <p> داخل Shadow DOM العميق",
        "اختراق مكونات الويب المعزولة (ShadowRoot) للوصول لعناصر <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_NO_CACHE_RELOAD(
        10,
        "١٠. إعادة تحميل بدون كاش + استخراج <p>",
        "مسح كاش المتصفح وإعادة التحميل بالكامل ثم استخراج <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_DESKTOP_UA(
        11,
        "١١. محاكاة متصفح سطح المكتب + استخراج <p>",
        "تبديل هوية المتصفح إلى Chrome Desktop لإظهار شبكة الأرقام الكاملة",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_TAB_AND_FILTER_SWEEP(
        12,
        "١٢. تبديل التبويبات والفلاتر التلقائي + <p>",
        "فحص تبويبات وفلاتر الفئات داخل الصفحة وتجميع عناصر <p> منها",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    NET_FETCH_XHR_INTERCEPT(
        13,
        "١٣. اعتراض طلبات fetch و XHR تلقائيًا",
        "حقن مراقب حي لطلبات API أثناء التمرير والتقاط الأرقام من JSON",
        MethodCategory.NETWORK_STATE,
        false
    ),
    NET_PERFORMANCE_RESOURCES(
        14,
        "١٤. تتبع موارد الشبكة وإعادة جلب JSON",
        "قراءة روابط API المسجلة في Performance API وإعادة جلبها تلقائيًا",
        MethodCategory.NETWORK_STATE,
        false
    ),
    NET_EMBEDDED_HYDRATION_STATE(
        15,
        "١٥. استخراج حالة الصفحة المضمنة (__NEXT_DATA__/JSON)",
        "فحص نصوص JSON وحالة التطبيق المضمنة داخل وسوم script",
        MethodCategory.NETWORK_STATE,
        false
    ),
    NET_WEB_STORAGE_CACHE(
        16,
        "١٦. فحص localStorage و sessionStorage",
        "استخراج الأرقام المخزنة مؤقتًا في ذاكرة المتصفح المحلية",
        MethodCategory.NETWORK_STATE,
        false
    ),
    HTTP_MOBILE_P(
        17,
        "١٧. جلب HTTP مباشر (موبايل) لعناصر <p>",
        "تحميل HTML عبر OkHttp بهوية أندرويد واستخراج <p> فقط",
        MethodCategory.HTTP_DIRECT,
        true
    ),
    HTTP_DESKTOP_P(
        18,
        "١٨. جلب HTTP مباشر (سطح المكتب) لعناصر <p>",
        "تحميل HTML بهوية Desktop Chrome واستخراج عناصر <p> فقط",
        MethodCategory.HTTP_DIRECT,
        true
    ),
    HTTP_NOCACHE_MINIMAL_P(
        19,
        "١٩. جلب HTTP بدون كاش وبصيغة خفيفة + <p>",
        "طلب خفيف مع تعطيل الكاش للوصول لأحدث استجابة HTML من الخادم",
        MethodCategory.HTTP_DIRECT,
        true
    ),
    HTTP_RAW_HTML_ALL_TAGS(
        20,
        "٢٠. جلب HTTP وفحص جميع الوسوم النصية",
        "تحليل كامل النصوص داخل HTML (span, div, td, p) كمسار تشخيصي",
        MethodCategory.HTTP_DIRECT,
        false
    ),
    HTTP_DISCOVERED_API_ENDPOINTS(
        21,
        "٢١. استكشاف روابط API من HTML وجلبها",
        "استخراج مسارات /api/ و .json من الصفحة وجلب بياناتها تلقائيًا",
        MethodCategory.HTTP_DIRECT,
        false
    ),
    DOM_ALL_TEXT_TREEWALKER(
        22,
        "٢٢. مسح شجرة النص الكاملة (DOM TreeWalker)",
        "استخراج 010 من كل عقدة نصية بالصفحة حتى خارج وسوم <p>",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    DOM_ARIA_DATA_ATTRIBUTES(
        23,
        "٢٣. استخراج تشخيصي من aria-label و data-*",
        "قراءة السمات المخفية وإمكانية الوصول (خارج نطاق <p> القياسي)",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    SYSTEM_CLIPBOARD_AUTO(
        24,
        "٢٤. الاستخراج التلقائي من الحافظة (Clipboard)",
        "تحليل النص أو كود HTML المنسوخ في حافظة الجهاز فورًا",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    SYSTEM_FILE_IMPORT(
        25,
        "٢٥. الاستيراد التلقائي من ملف (HTML / TXT / JSON)",
        "اختيار ملف محفوظ على الجهاز وتطبيق الاستخراج والمواصفة فورًا",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    MASTER_MULTI_METHOD_RUN(
        26,
        "٢٦. التشغيل الشامل التلقائي (دمج أفضل الطرق)",
        "تشغيل التمرير + Shadow DOM + اعتراض XHR + HTTP ودمج النتائج تلقائيًا",
        MethodCategory.DOM_PARAGRAPH,
        false
    ),
    // --- 20 Additional Automatic Extraction Methods (27..46) ---
    DOM_P_CARD_CONTAINERS(
        27,
        "٢٧. استخراج <p> داخل بطاقات وقوائم العرض",
        "استهداف عناصر <p> داخل article و li و tr وبطاقات الأرقام بالصفحة",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_HEADINGS_AND_BADGES(
        28,
        "٢٨. استخراج من العناوين والشارات (h1–h6, span, strong)",
        "فحص وسوم العناوين والنصوص البارزة والشارات داخل DOM الحالي",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    DOM_SELECT_OPTIONS_INPUTS(
        29,
        "٢٩. استخراج من القوائم المنسدلة وحقول الإدخال",
        "قراءة قيم <select> و <option> و <input> وعناصر الاختيار",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    DOM_LINKS_AND_TEL_URIS(
        30,
        "٣٠. استخراج من الروابط ومعاملات URL و tel:",
        "فحص روابط <a href> ومعاملات الاستعلام وروابط الاتصال الهاتفية",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    DOM_P_SEARCH_PREFIX_SWEEP(
        31,
        "٣١. البحث التلقائي ببادئات 0100–0109 + <p>",
        "حقن بادئات البحث في حقل البحث بالصفحة وتجميع عناصر <p> الناتجة",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_ACCORDION_EXPAND(
        32,
        "٣٢. فتح القوائم المطوية والأكورديون + استخراج <p>",
        "توسيع جميع العناصر المطوية والمغلقة تلقائيًا ثم قراءة فقرات <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_NORMALIZED_FORMAT_AND_ARABIC(
        33,
        "٣٣. استخراج <p> مع تطبيع الأرقام الهندية والفواصل",
        "تحويل ٠١٠... والأرقام المفصولة بشرطات أو نقاط داخل <p> فقط",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_RENDERED_INNER_TEXT(
        34,
        "٣٤. مسح النص المرئي الكامل (body.innerText)",
        "استخراج كل رقم 010 ظاهر فعليًا للمستخدم على شاشة المتصفح",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    DOM_P_ARABIC_PORTAL_SWITCH(
        35,
        "٣٥. التحويل التلقائي للبوابة العربية (/ar/) + <p>",
        "فتح نسخة /ar/ من صفحة فودافون تلقائيًا واستخراج عناصر <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    DOM_P_TEMPLATES_AND_NOSCRIPT(
        36,
        "٣٦. فحص قوالب <template> و <noscript> المخبأة",
        "استكشاف قوالب HTML غير المرسومة في الصفحة بحثًا عن فقرات <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    NET_JSON_LD_AND_META(
        37,
        "٣٧. فحص بيانات JSON-LD ووسوم <meta>",
        "قراءة البيانات المهيكلة Schema.org ووسوم الميتا داخل الصفحة",
        MethodCategory.NETWORK_STATE,
        false
    ),
    NET_INDEXED_DB_SCAN(
        38,
        "٣٨. فحص قواعد بيانات المتصفح (IndexedDB)",
        "استعلام مخازن IndexedDB المحلية للموقع لاستخراج القوائم المخزنة",
        MethodCategory.NETWORK_STATE,
        false
    ),
    NET_CACHE_STORAGE_SCAN(
        39,
        "٣٩. فحص ذاكرة الكاش للخدمة (CacheStorage)",
        "فحص استجابات الشبكة المخزنة في Cache API وتفريغ أرقام 010",
        MethodCategory.NETWORK_STATE,
        false
    ),
    NET_COOKIES_AND_WINDOW_GLOBALS(
        40,
        "٤٠. فحص الكوكيز ومتغيرات window العالمية",
        "قراءة document.cookie وكائنات الحالة العامة مثل dataLayer و __INITIAL_STATE__",
        MethodCategory.NETWORK_STATE,
        false
    ),
    HTTP_CANONICAL_NO_TRACKING_P(
        41,
        "٤١. جلب HTTP بالرابط النظيف (دون معاملات التتبع) + <p>",
        "إزالة c_id و c_source والإبقاء على المعاملات الأساسية ثم استخراج <p>",
        MethodCategory.HTTP_DIRECT,
        true
    ),
    HTTP_SEARCH_BOT_SSR_P(
        42,
        "٤٢. جلب HTTP بهوية محرك بحث (SSR Pre-render) + <p>",
        "طلب نسخة التهيئة المسبقة لمحركات البحث واستخراج عناصر <p> فقط",
        MethodCategory.HTTP_DIRECT,
        true
    ),
    HTTP_SITEMAP_AND_ROBOTS_CRAWL(
        43,
        "٤٣. استكشاف خريطة الموقع (sitemap/robots) + <p>",
        "فحص sitemap.xml لاستكشاف صفحات الأرقام المرتبطة وجلب <p> منها",
        MethodCategory.HTTP_DIRECT,
        true
    ),
    AI_GEMINI_SEMANTIC_EXTRACTOR(
        44,
        "٤٤. الاستخراج الذكي بـ Gemini (التفكير العميق)",
        "تحليل نصوص <p> والصفحة بالذكاء الاصطناعي لتدقيق الأرقام واستخراجها",
        MethodCategory.DIAGNOSTIC_SYSTEM,
        false
    ),
    DOM_P_SCROLL_AND_MUTATION_SYNC(
        45,
        "٤٥. التمرير المتدرج + مراقبة Mutation المتزامنة + <p>",
        "دمج التمرير البطيء مع انتظار استقرار DOM بعد كل خطوة وجمع <p>",
        MethodCategory.DOM_PARAGRAPH,
        true
    ),
    ULTIMATE_ALL_45_SWEEP(
        46,
        "٤٦. الفحص الشامل الأقصى (توحيد جميع المسارات)",
        "تشغيل التمرير المتزامن + البطاقات + الأكورديون + الشبكة + HTTP معًا",
        MethodCategory.DOM_PARAGRAPH,
        false
    )
}
