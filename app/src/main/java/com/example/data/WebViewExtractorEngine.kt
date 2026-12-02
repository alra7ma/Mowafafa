package com.example.data

import android.webkit.JavascriptInterface
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONTokener
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class WebViewAsyncBridge {
    private val pending = ConcurrentHashMap<String, (String) -> Unit>()

    fun register(requestId: String, callback: (String) -> Unit) {
        pending[requestId] = callback
    }

    fun unregister(requestId: String) {
        pending.remove(requestId)
    }

    @JavascriptInterface
    fun postExtractionResult(requestId: String, jsonPayload: String) {
        val cb = pending.remove(requestId) ?: return
        cb(jsonPayload)
    }
}

object WebViewExtractorEngine {

    const val BRIDGE_NAME = "AndroidExtractorBridge"

    suspend fun runSyncJsonArray(
        webView: WebView,
        jsExpression: String
    ): List<String> = withContext(Dispatchers.Main) {
        val raw = suspendCancellableCoroutine<String?> { cont ->
            webView.evaluateJavascript(jsExpression) { result ->
                if (cont.isActive) cont.resume(result)
            }
        }
        withContext(Dispatchers.Default) {
            parseJsonStringList(raw)
        }
    }

    suspend fun runAsyncJsonArray(
        webView: WebView,
        bridge: WebViewAsyncBridge,
        timeoutMs: Long = 16_000L,
        scriptBuilder: (requestId: String) -> String
    ): List<String> {
        val requestId = UUID.randomUUID().toString()
        val raw = try {
            withTimeout(timeoutMs) {
                suspendCancellableCoroutine<String> { cont ->
                    bridge.register(requestId) { payload ->
                        if (cont.isActive) cont.resume(payload)
                    }
                    cont.invokeOnCancellation {
                        bridge.unregister(requestId)
                    }
                    webView.post {
                        webView.evaluateJavascript(scriptBuilder(requestId), null)
                    }
                }
            }
        } finally {
            bridge.unregister(requestId)
        }
        return withContext(Dispatchers.Default) {
            parseJsonStringList(raw)
        }
    }

    fun parseJsonStringList(rawJsResult: String?): List<String> {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return emptyList()
        return try {
            var parsed: Any? = JSONTokener(rawJsResult).nextValue()
            if (parsed is String) {
                parsed = JSONTokener(parsed).nextValue()
            }
            val array = parsed as? JSONArray ?: return emptyList()
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val item = array.optString(i, "")
                    if (item.isNotBlank()) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private const val JS_READ_P = """
        function __readP(el) {
          var c = el.cloneNode(true);
          var brs = c.querySelectorAll('br');
          for (var i = 0; i < brs.length; i++) { brs[i].replaceWith(' '); }
          return (c.textContent || '').trim();
        }
        function __collectAllP(doc) {
          var out = [];
          var ps = doc.querySelectorAll('p');
          for (var i = 0; i < ps.length; i++) {
            var t = __readP(ps[i]);
            if (t) out.push(t);
          }
          return out;
        }
    """

    // 1. Immediate <p>
    const val JS_IMMEDIATE_P = """
        (function(){
          $JS_READ_P
          return JSON.stringify(__collectAllP(document));
        })();
    """

    // 2. MutationObserver wait until quiet window
    fun jsMutationWait(requestId: String): String = """
        (function(){
          $JS_READ_P
          var done = false;
          var timer = null;
          function finish() {
            if (done) return;
            done = true;
            try { obs.disconnect(); } catch(e){}
            window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(__collectAllP(document)));
          }
          var obs = new MutationObserver(function(){
            clearTimeout(timer);
            timer = setTimeout(finish, 900);
          });
          if (document.body) {
            obs.observe(document.body, { childList: true, subtree: true, characterData: true });
          }
          timer = setTimeout(finish, 1400);
          setTimeout(finish, 5500);
        })();
    """.trimIndent()

    // 3. Auto-scroll full page + collect <p>
    fun jsAutoScroll(requestId: String): String = """
        (function(){
          $JS_READ_P
          var collected = [];
          var seen = {};
          function harvest() {
            var arr = __collectAllP(document);
            for (var i = 0; i < arr.length; i++) {
              if (!seen[arr[i]]) { seen[arr[i]] = true; collected.push(arr[i]); }
            }
          }
          harvest();
          var steps = 0;
          var iv = setInterval(function(){
            window.scrollBy(0, Math.max(400, window.innerHeight * 0.8));
            harvest();
            steps++;
            var atBottom = (window.innerHeight + window.scrollY) >= (document.body.scrollHeight - 40);
            if (atBottom || steps >= 12) {
              clearInterval(iv);
              setTimeout(function(){
                harvest();
                window.scrollTo(0, 0);
                window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(collected));
              }, 700);
            }
          }, 420);
        })();
    """.trimIndent()

    // 4. Click "Load More" / "Show More" buttons repeatedly + collect <p>
    fun jsClickLoadMore(requestId: String): String = """
        (function(){
          $JS_READ_P
          var collected = [];
          function harvest() {
            var arr = __collectAllP(document);
            for (var i = 0; i < arr.length; i++) { collected.push(arr[i]); }
          }
          var clicks = 0;
          function step() {
            harvest();
            var btns = Array.from(document.querySelectorAll('button, a, [role="button"]'));
            var target = btns.find(function(b){
              var txt = (b.innerText || b.textContent || '').toLowerCase();
              var disabled = b.disabled || b.getAttribute('aria-disabled') === 'true';
              return !disabled && (
                txt.indexOf('load more') >= 0 ||
                txt.indexOf('show more') >= 0 ||
                txt.indexOf('see more') >= 0 ||
                txt.indexOf('view more') >= 0 ||
                txt.indexOf('عرض المزيد') >= 0 ||
                txt.indexOf('المزيد') >= 0
              );
            });
            if (target && clicks < 8) {
              clicks++;
              try { target.scrollIntoView({block:'center'}); target.click(); } catch(e){}
              setTimeout(step, 1100);
            } else {
              harvest();
              window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(collected));
            }
          }
          step();
        })();
    """.trimIndent()

    // 5. Auto-advance pagination buttons
    fun jsAutoPagination(requestId: String): String = """
        (function(){
          $JS_READ_P
          var collected = [];
          function harvest() {
            var arr = __collectAllP(document);
            for (var i = 0; i < arr.length; i++) { collected.push(arr[i]); }
          }
          var rounds = 0;
          function nextStep() {
            harvest();
            var candidates = Array.from(document.querySelectorAll('button, a, [role="button"]'));
            var nextBtn = candidates.find(function(el){
              var disabled = el.disabled || el.getAttribute('aria-disabled') === 'true' || (el.className || '').indexOf('disabled') >= 0;
              if (disabled) return false;
              var aria = (el.getAttribute('aria-label') || '').toLowerCase();
              var txt = (el.innerText || el.textContent || '').trim().toLowerCase();
              return aria.indexOf('next') >= 0 || txt === 'next' || txt === 'التالي' || txt === '>' || txt === '›' || txt === '»';
            });
            if (nextBtn && rounds < 6) {
              rounds++;
              try { nextBtn.scrollIntoView({block:'center'}); nextBtn.click(); } catch(e){}
              setTimeout(nextStep, 1200);
            } else {
              harvest();
              window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(collected));
            }
          }
          nextStep();
        })();
    """.trimIndent()

    // 6. Swipe / scroll horizontal carousels & sliders
    fun jsCarouselSwipe(requestId: String): String = """
        (function(){
          $JS_READ_P
          var collected = [];
          function harvest() {
            var arr = __collectAllP(document);
            for (var i = 0; i < arr.length; i++) { collected.push(arr[i]); }
          }
          harvest();
          var tracks = Array.from(document.querySelectorAll('[class*="swiper"], [class*="slick"], [class*="carousel"], [class*="slider"]'));
          for (var i = 0; i < tracks.length; i++) {
            try { tracks[i].scrollLeft += 600; } catch(e){}
          }
          var nextArrows = Array.from(document.querySelectorAll('[class*="next"], [aria-label*="next" i]')).slice(0, 6);
          var idx = 0;
          function clickArrows() {
            harvest();
            if (idx < nextArrows.length) {
              try { nextArrows[idx].click(); } catch(e){}
              idx++;
              setTimeout(clickArrows, 450);
            } else {
              harvest();
              window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(collected));
            }
          }
          clickArrows();
        })();
    """.trimIndent()

    // 7. Visible <p> elements only
    const val JS_VISIBLE_P_ONLY = """
        (function(){
          $JS_READ_P
          var out = [];
          var ps = document.querySelectorAll('p');
          for (var i = 0; i < ps.length; i++) {
            var p = ps[i];
            var st = window.getComputedStyle(p);
            var rect = p.getBoundingClientRect();
            if (st.display !== 'none' && st.visibility !== 'hidden' && parseFloat(st.opacity || '1') > 0 && rect.width > 0 && rect.height > 0) {
              var t = __readP(p);
              if (t) out.push(t);
            }
          }
          return JSON.stringify(out);
        })();
    """

    // 8. Hidden <p> + accessible iframes
    const val JS_HIDDEN_AND_IFRAMES = """
        (function(){
          $JS_READ_P
          var out = __collectAllP(document);
          var frames = document.querySelectorAll('iframe');
          for (var i = 0; i < frames.length; i++) {
            try {
              var doc = frames[i].contentDocument || (frames[i].contentWindow && frames[i].contentWindow.document);
              if (doc) {
                var fArr = __collectAllP(doc);
                for (var j = 0; j < fArr.length; j++) out.push(fArr[j]);
              }
            } catch(e){}
          }
          return JSON.stringify(out);
        })();
    """

    // 9. Deep Shadow DOM traversal for <p>
    const val JS_SHADOW_DOM_P = """
        (function(){
          $JS_READ_P
          var out = [];
          function walk(root) {
            if (!root) return;
            var ps = root.querySelectorAll ? root.querySelectorAll('p') : [];
            for (var i = 0; i < ps.length; i++) {
              var t = __readP(ps[i]);
              if (t) out.push(t);
            }
            var all = root.querySelectorAll ? root.querySelectorAll('*') : [];
            for (var j = 0; j < all.length; j++) {
              if (all[j].shadowRoot) walk(all[j].shadowRoot);
            }
          }
          walk(document);
          return JSON.stringify(out);
        })();
    """

    // 12. Tab & Filter sweep
    fun jsTabAndFilterSweep(requestId: String): String = """
        (function(){
          $JS_READ_P
          var collected = [];
          function harvest() {
            var arr = __collectAllP(document);
            for (var i = 0; i < arr.length; i++) collected.push(arr[i]);
          }
          var tabs = Array.from(document.querySelectorAll('[role="tab"], [class*="tab"], [class*="filter"] button')).slice(0, 6);
          var idx = 0;
          function nextTab() {
            harvest();
            if (idx < tabs.length) {
              try { tabs[idx].click(); } catch(e){}
              idx++;
              setTimeout(nextTab, 750);
            } else {
              harvest();
              window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(collected));
            }
          }
          nextTab();
        })();
    """.trimIndent()

    // 13. Intercept live fetch/XHR payloads while scrolling
    fun jsInterceptFetchXhr(requestId: String): String = """
        (function(){
          var payloads = [];
          var origFetch = window.fetch;
          var origOpen = XMLHttpRequest.prototype.open;
          var origSend = XMLHttpRequest.prototype.send;
          if (!window.__vodafoneFetchPatched) {
            window.__vodafoneFetchPatched = true;
            window.fetch = function() {
              return origFetch.apply(this, arguments).then(function(res){
                try {
                  res.clone().text().then(function(txt){
                    if (txt && txt.indexOf('010') >= 0) payloads.push(txt);
                  });
                } catch(e){}
                return res;
              });
            };
            XMLHttpRequest.prototype.open = function(m, u) {
              this.__url = u;
              return origOpen.apply(this, arguments);
            };
            XMLHttpRequest.prototype.send = function() {
              this.addEventListener('load', function(){
                try {
                  if (this.responseText && this.responseText.indexOf('010') >= 0) {
                    payloads.push(this.responseText);
                  }
                } catch(e){}
              });
              return origSend.apply(this, arguments);
            };
          }
          window.scrollBy(0, 700);
          var btns = Array.from(document.querySelectorAll('button, [role="button"]')).filter(function(b){
            var t = (b.innerText || '').toLowerCase();
            return t.indexOf('more') >= 0 || t.indexOf('next') >= 0 || t.indexOf('المزيد') >= 0;
          });
          if (btns.length > 0) { try { btns[0].click(); } catch(e){} }
          setTimeout(function(){
            var extracted = [];
            var rx = /(?<!\d)010\d{8}(?!\d)/g;
            for (var i = 0; i < payloads.length; i++) {
              var m = payloads[i].match(rx);
              if (m) extracted = extracted.concat(m);
            }
            window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(extracted));
          }, 3200);
        })();
    """.trimIndent()

    // 14. Performance resource URLs
    const val JS_PERFORMANCE_RESOURCE_URLS = """
        (function(){
          var entries = performance.getEntriesByType ? performance.getEntriesByType('resource') : [];
          var urls = [];
          for (var i = 0; i < entries.length; i++) {
            var u = entries[i].name || '';
            var type = entries[i].initiatorType || '';
            if ((type === 'fetch' || type === 'xmlhttprequest' || u.indexOf('number') >= 0 || u.indexOf('api') >= 0 || u.indexOf('.json') >= 0) && u.indexOf('http') === 0) {
              if (urls.indexOf(u) < 0) urls.push(u);
            }
          }
          return JSON.stringify(urls.slice(0, 12));
        })();
    """

    // 15. Embedded hydration / script JSON state
    const val JS_EMBEDDED_STATE = """
        (function(){
          var blobs = [];
          var scripts = document.querySelectorAll('script');
          for (var i = 0; i < scripts.length; i++) {
            var t = scripts[i].textContent || '';
            if (t.indexOf('010') >= 0) blobs.push(t);
          }
          if (window.__NEXT_DATA__) { try { blobs.push(JSON.stringify(window.__NEXT_DATA__)); } catch(e){} }
          if (window.__NUXT__) { try { blobs.push(JSON.stringify(window.__NUXT__)); } catch(e){} }
          var out = [];
          var rx = /(?<!\d)010\d{8}(?!\d)/g;
          for (var j = 0; j < blobs.length; j++) {
            var m = blobs[j].match(rx);
            if (m) out = out.concat(m);
          }
          return JSON.stringify(out);
        })();
    """

    // 16. Web Storage (localStorage / sessionStorage)
    const val JS_WEB_STORAGE = """
        (function(){
          var out = [];
          var rx = /(?<!\d)010\d{8}(?!\d)/g;
          [window.localStorage, window.sessionStorage].forEach(function(st){
            try {
              for (var i = 0; i < st.length; i++) {
                var k = st.key(i);
                var v = st.getItem(k) || '';
                var m = v.match(rx);
                if (m) out = out.concat(m);
              }
            } catch(e){}
          });
          return JSON.stringify(out);
        })();
    """

    // 22. Full DOM TreeWalker (all text nodes)
    const val JS_ALL_TEXT_TREEWALKER = """
        (function(){
          var out = [];
          if (!document.body) return '[]';
          var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null, false);
          var node;
          while ((node = walker.nextNode())) {
            var parentTag = node.parentElement ? node.parentElement.tagName : '';
            if (parentTag === 'SCRIPT' || parentTag === 'STYLE' || parentTag === 'NOSCRIPT') continue;
            var txt = (node.nodeValue || '').trim();
            if (txt.indexOf('010') >= 0) out.push(txt);
          }
          return JSON.stringify(out);
        })();
    """

    // 23. Diagnostic aria-label / data-* / id attributes
    const val JS_ARIA_DATA_ATTRIBUTES = """
        (function(){
          var out = [];
          var els = document.querySelectorAll('[aria-label], [id], [title], [data-number], [data-msisdn]');
          var rx = /(?<!\d)010\d{8}(?!\d)/g;
          for (var i = 0; i < els.length; i++) {
            var attrs = els[i].attributes;
            for (var j = 0; j < attrs.length; j++) {
              var m = (attrs[j].value || '').match(rx);
              if (m) out = out.concat(m);
            }
          }
          return JSON.stringify(out);
        })();
    """

    // 27. <p> inside semantic card / list / table containers
    const val JS_CARD_CONTAINERS_P = """
        (function(){
          $JS_READ_P
          var out = [];
          var ps = document.querySelectorAll('article p, li p, tr p, [class*="card"] p, [class*="number"] p, [class*="item"] p');
          for (var i = 0; i < ps.length; i++) {
            var t = __readP(ps[i]);
            if (t) out.push(t);
          }
          return JSON.stringify(out);
        })();
    """

    // 28. Headings, spans, strong, label
    const val JS_HEADINGS_AND_BADGES = """
        (function(){
          var out = [];
          var els = document.querySelectorAll('h1, h2, h3, h4, h5, h6, strong, b, label, span');
          for (var i = 0; i < els.length; i++) {
            var t = (els[i].textContent || '').trim();
            if (t.indexOf('010') >= 0 && t.length <= 120) out.push(t);
          }
          return JSON.stringify(out);
        })();
    """

    // 29. Select options & inputs
    const val JS_SELECT_OPTIONS_INPUTS = """
        (function(){
          var out = [];
          var els = document.querySelectorAll('option, input, datalist option, [role="option"]');
          for (var i = 0; i < els.length; i++) {
            var v = (els[i].value || '') + ' ' + (els[i].textContent || '');
            if (v.indexOf('010') >= 0) out.push(v.trim());
          }
          return JSON.stringify(out);
        })();
    """

    // 30. Links & tel: URIs
    const val JS_LINKS_AND_TEL = """
        (function(){
          var out = [];
          var links = document.querySelectorAll('a[href]');
          for (var i = 0; i < links.length; i++) {
            var href = links[i].getAttribute('href') || '';
            var txt = (links[i].textContent || '').trim();
            if (href.indexOf('010') >= 0) out.push(href);
            if (txt.indexOf('010') >= 0) out.push(txt);
          }
          return JSON.stringify(out);
        })();
    """

    // 31. Search prefix sweep 0100..0109 in search inputs + <p>
    fun jsSearchPrefixSweep(requestId: String): String = """
        (function(){
          $JS_READ_P
          var collected = [];
          function harvest() {
            var arr = __collectAllP(document);
            for (var i = 0; i < arr.length; i++) collected.push(arr[i]);
          }
          harvest();
          var input = document.querySelector('input[type="search"], input[type="tel"], input[type="text"], input[placeholder*="010"], input[placeholder*="search" i]');
          if (!input) {
            window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(collected));
            return;
          }
          var prefixes = ['0100', '0101', '0102', '0106', '0109'];
          var idx = 0;
          var nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
          function step() {
            harvest();
            if (idx < prefixes.length) {
              try {
                nativeSetter.call(input, prefixes[idx]);
                input.dispatchEvent(new Event('input', { bubbles: true }));
                input.dispatchEvent(new Event('change', { bubbles: true }));
              } catch(e){}
              idx++;
              setTimeout(step, 950);
            } else {
              try {
                nativeSetter.call(input, '');
                input.dispatchEvent(new Event('input', { bubbles: true }));
              } catch(e){}
              harvest();
              window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(collected));
            }
          }
          step();
        })();
    """.trimIndent()

    // 32. Expand accordions & collapsed details + <p>
    fun jsExpandAccordions(requestId: String): String = """
        (function(){
          $JS_READ_P
          var toggles = Array.from(document.querySelectorAll('[aria-expanded="false"], details:not([open]) > summary, [class*="accordion"] button')).slice(0, 12);
          for (var i = 0; i < toggles.length; i++) {
            try { toggles[i].click(); } catch(e){}
          }
          var details = document.querySelectorAll('details');
          for (var j = 0; j < details.length; j++) {
            try { details[j].open = true; } catch(e){}
          }
          setTimeout(function(){
            window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(__collectAllP(document)));
          }, 800);
        })();
    """.trimIndent()

    // 33. Arabic-Indic digits & formatted <p>
    const val JS_NORMALIZED_ARABIC_AND_FORMAT_P = """
        (function(){
          $JS_READ_P
          var map = {'٠':'0','١':'1','٢':'2','٣':'3','٤':'4','٥':'5','٦':'6','٧':'7','٨':'8','٩':'9'};
          var arr = __collectAllP(document);
          var out = [];
          for (var i = 0; i < arr.length; i++) {
            var s = arr[i].replace(/[٠-٩]/g, function(d){ return map[d] || d; });
            out.push(s);
          }
          return JSON.stringify(out);
        })();
    """

    // 34. Rendered body.innerText
    const val JS_BODY_INNER_TEXT = """
        (function(){
          var txt = document.body ? (document.body.innerText || '') : '';
          var lines = txt.split(/\r?\n/);
          var out = [];
          for (var i = 0; i < lines.length; i++) {
            var l = lines[i].trim();
            if (l.indexOf('010') >= 0) out.push(l);
          }
          return JSON.stringify(out);
        })();
    """

    // 36. <template> & <noscript> blocks
    const val JS_TEMPLATES_AND_NOSCRIPT = """
        (function(){
          $JS_READ_P
          var out = [];
          var tpls = document.querySelectorAll('template');
          for (var i = 0; i < tpls.length; i++) {
            try {
              var frag = tpls[i].content;
              if (frag) {
                var ps = frag.querySelectorAll('p');
                for (var j = 0; j < ps.length; j++) {
                  var t = __readP(ps[j]);
                  if (t) out.push(t);
                }
              }
            } catch(e){}
          }
          var nos = document.querySelectorAll('noscript');
          for (var k = 0; k < nos.length; k++) {
            var nt = (nos[k].textContent || '').trim();
            if (nt.indexOf('010') >= 0) out.push(nt);
          }
          return JSON.stringify(out);
        })();
    """

    // 37. JSON-LD and meta tags
    const val JS_JSON_LD_AND_META = """
        (function(){
          var out = [];
          var rx = /(?<!\d)010\d{8}(?!\d)/g;
          var lds = document.querySelectorAll('script[type="application/ld+json"]');
          for (var i = 0; i < lds.length; i++) {
            var m = (lds[i].textContent || '').match(rx);
            if (m) out = out.concat(m);
          }
          var metas = document.querySelectorAll('meta[content]');
          for (var j = 0; j < metas.length; j++) {
            var mm = (metas[j].getAttribute('content') || '').match(rx);
            if (mm) out = out.concat(mm);
          }
          return JSON.stringify(out);
        })();
    """

    // 38. IndexedDB async scan
    fun jsIndexedDbScan(requestId: String): String = """
        (function(){
          var out = [];
          var rx = /(?<!\d)010\d{8}(?!\d)/g;
          function done() {
            window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(out));
          }
          if (!window.indexedDB || !window.indexedDB.databases) {
            done();
            return;
          }
          window.indexedDB.databases().then(function(dbs){
            if (!dbs || dbs.length === 0) { done(); return; }
            var pending = dbs.length;
            dbs.forEach(function(info){
              try {
                var req = window.indexedDB.open(info.name);
                req.onsuccess = function(ev){
                  var db = ev.target.result;
                  var stores = Array.from(db.objectStoreNames || []);
                  if (stores.length === 0) {
                    db.close();
                    if (--pending === 0) done();
                    return;
                  }
                  var sp = stores.length;
                  stores.forEach(function(sn){
                    try {
                      var tx = db.transaction(sn, 'readonly');
                      var getAll = tx.objectStore(sn).getAll();
                      getAll.onsuccess = function(){
                        try {
                          var str = JSON.stringify(getAll.result || []);
                          var m = str.match(rx);
                          if (m) out = out.concat(m);
                        } catch(e){}
                        if (--sp === 0) { db.close(); if (--pending === 0) done(); }
                      };
                      getAll.onerror = function(){
                        if (--sp === 0) { db.close(); if (--pending === 0) done(); }
                      };
                    } catch(e){
                      if (--sp === 0) { db.close(); if (--pending === 0) done(); }
                    }
                  });
                };
                req.onerror = function(){ if (--pending === 0) done(); };
              } catch(e){ if (--pending === 0) done(); }
            });
          }).catch(done);
          setTimeout(done, 4500);
        })();
    """.trimIndent()

    // 39. CacheStorage async scan
    fun jsCacheStorageScan(requestId: String): String = """
        (function(){
          var out = [];
          var rx = /(?<!\d)010\d{8}(?!\d)/g;
          function done() {
            window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(out));
          }
          if (!window.caches || !window.caches.keys) { done(); return; }
          window.caches.keys().then(function(names){
            if (!names || names.length === 0) { done(); return; }
            Promise.all(names.slice(0, 5).map(function(name){
              return window.caches.open(name).then(function(cache){
                return cache.keys().then(function(reqs){
                  return Promise.all(reqs.slice(0, 10).map(function(req){
                    return cache.match(req).then(function(resp){
                      if (!resp) return;
                      return resp.text().then(function(t){
                        var m = (t || '').match(rx);
                        if (m) out = out.concat(m);
                      }).catch(function(){});
                    });
                  }));
                });
              });
            })).then(done).catch(done);
          }).catch(done);
          setTimeout(done, 4500);
        })();
    """.trimIndent()

    // 40. Cookies & top-level window state globals
    const val JS_COOKIES_AND_WINDOW_GLOBALS = """
        (function(){
          var out = [];
          var rx = /(?<!\d)010\d{8}(?!\d)/g;
          var cm = (document.cookie || '').match(rx);
          if (cm) out = out.concat(cm);
          var keys = ['__INITIAL_STATE__', '__PRELOADED_STATE__', '__APOLLO_STATE__', 'dataLayer', 'digitalData', '__NUXT__', '__NEXT_DATA__'];
          for (var i = 0; i < keys.length; i++) {
            try {
              var v = window[keys[i]];
              if (v) {
                var m = JSON.stringify(v).match(rx);
                if (m) out = out.concat(m);
              }
            } catch(e){}
          }
          return JSON.stringify(out);
        })();
    """

    // 45. Synchronized incremental scroll + mutation settle
    fun jsScrollAndMutationSync(requestId: String): String = """
        (function(){
          $JS_READ_P
          var collected = [];
          var seen = {};
          function harvest() {
            var arr = __collectAllP(document);
            for (var i = 0; i < arr.length; i++) {
              if (!seen[arr[i]]) { seen[arr[i]] = true; collected.push(arr[i]); }
            }
          }
          var step = 0;
          function runStep() {
            harvest();
            var atBottom = (window.innerHeight + window.scrollY) >= (document.body.scrollHeight - 40);
            if (atBottom || step >= 8) {
              window.scrollTo(0, 0);
              window.$BRIDGE_NAME.postExtractionResult('$requestId', JSON.stringify(collected));
              return;
            }
            step++;
            window.scrollBy(0, Math.max(350, window.innerHeight * 0.65));
            var settled = false;
            var t = setTimeout(function(){
              if (!settled) { settled = true; try { obs.disconnect(); } catch(e){} runStep(); }
            }, 850);
            var obs = new MutationObserver(function(){
              clearTimeout(t);
              t = setTimeout(function(){
                if (!settled) { settled = true; try { obs.disconnect(); } catch(e){} runStep(); }
              }, 450);
            });
            if (document.body) obs.observe(document.body, { childList: true, subtree: true });
          }
          runStep();
        })();
    """.trimIndent()
}
