package com.kyra2214.multbox.platform.webview

import android.util.Log
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Diagnostic probe for blank Venice pages. Runs before page scripts on venice.ai origins and
 * reports to the console (visible in the Logs tab, search "[mb]"):
 * uncaught errors, rejected promises, failed/HTTP-error fetch calls, resource timings, and
 * periodic snapshots of the DOM (body size, videos, canvases and the element at screen center).
 * This probe is retained only for opt-in experiments. It is disabled in normal builds because
 * wrapping fetch/XHR can interfere with modern SPA networking and chat submission.
 * Normal diagnostics use native WebView callbacks and do not patch page APIs.
 */
object PagePulseProbe {
    const val ENABLED = false
    private const val TAG = "MultboxWebView"
    private val origins = setOf("https://venice.ai", "https://*.venice.ai")

    private const val SCRIPT = """
(function () {
  if (window.__mbProbe) return;
  window.__mbProbe = true;
  function log(m) { try { console.log('[mb] ' + m); } catch (e) {} }
  var t0 = Date.now();
  function since() { return ((Date.now() - t0) / 1000).toFixed(1) + 's'; }
  function short(u, n) { return String(u).replace(/^https?:\/\//, '').slice(0, n || 100); }
  log('probe start ' + location.href);
  window.addEventListener('error', function (e) {
    var t = e.target;
    if (t && t !== window && (t.src || t.href)) {
      log(since() + ' load error <' + t.tagName + '> ' + short(t.src || t.href));
    } else {
      log(since() + ' js error: ' + e.message + ' @' + (e.filename || '') + ':' + e.lineno);
    }
  }, true);
  window.addEventListener('unhandledrejection', function (e) {
    var r = e.reason;
    log(since() + ' rejection: ' + (r && (r.message || (r.toString && r.toString())) || r));
  });
  var inflight = {};
  var seq = 0;
  try {
    var of = window.fetch;
    if (of) {
      window.fetch = function () {
        var a = arguments;
        var u = short((a[0] && a[0].url) || a[0], 110);
        var id = ++seq;
        inflight[id] = { u: u, t: Date.now() };
        return of.apply(this, a).then(function (r) {
          delete inflight[id];
          if (!r.ok && r.type !== 'opaque') log(since() + ' fetch ' + r.status + ' ' + u);
          return r;
        }, function (err) {
          delete inflight[id];
          log(since() + ' fetch FAIL ' + err + ' ' + u);
          throw err;
        });
      };
    }
  } catch (e) {}
  try {
    var xo = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function (m, u) { this.__mb = short(u, 110); return xo.apply(this, arguments); };
    var xs = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.send = function () {
      var x = this, id = ++seq;
      inflight[id] = { u: 'XHR ' + x.__mb, t: Date.now() };
      x.addEventListener('loadend', function () {
        delete inflight[id];
        if (x.status >= 400) log(since() + ' xhr ' + x.status + ' ' + x.__mb);
      });
      return xs.apply(this, arguments);
    };
  } catch (e) {}
  try {
    new PerformanceObserver(function (list) {
      list.getEntries().forEach(function (e) {
        var s = e.responseStatus;
        if (s && s >= 400) log(since() + ' res ' + s + ' ' + short(e.name, 120));
      });
    }).observe({ type: 'resource', buffered: true });
  } catch (e) {}
  function pending() {
    var now = Date.now();
    var keys = Object.keys(inflight);
    if (!keys.length) return 'none';
    return keys.length + ': ' + keys.slice(0, 5).map(function (k) {
      return inflight[k].u + '(' + Math.round((now - inflight[k].t) / 1000) + 's)';
    }).join(' | ');
  }
  function clerkInfo() {
    var c = window.Clerk;
    return c ? 'Clerk(loaded=' + c.loaded + ',session=' + !!c.session + ',user=' + !!c.user + ')' : 'Clerk=absent';
  }
  function storageInfo() {
    var r = [];
    try { r.push('ls=' + localStorage.length); } catch (e) { r.push('ls=ERR'); }
    try { r.push('ss=' + sessionStorage.length); } catch (e) { r.push('ss=ERR'); }
    r.push('cookies=' + (document.cookie ? document.cookie.split(';').length : 0));
    r.push('cookieEnabled=' + navigator.cookieEnabled);
    return r.join(',');
  }
  function snap(tag) {
    try {
      var b = document.body;
      var vids = [].slice.call(document.querySelectorAll('video')).map(function (v) {
        return 'video(paused=' + v.paused + ',ready=' + v.readyState + ',net=' + v.networkState +
          ',err=' + (v.error && v.error.code) + ',' + v.videoWidth + 'x' + v.videoHeight + ')';
      }).join(' ');
      var c = document.elementFromPoint(innerWidth / 2, innerHeight / 2);
      var cs = c ? getComputedStyle(c) : null;
      var kids = b ? [].slice.call(b.children).slice(0, 8).map(function (n) {
        return n.tagName + (n.id ? '#' + n.id : '') + (typeof n.className === 'string' && n.className ? '.' + n.className.slice(0, 18) : '');
      }).join(',') : '';
      var text = b ? b.innerText.replace(/\s+/g, ' ').slice(0, 120) : '';
      log(tag + ' path=' + location.pathname + ' ready=' + document.readyState +
        ' vis=' + document.visibilityState + ' bodyKids=' + (b ? b.children.length : -1) +
        ' textLen=' + (b ? b.innerText.length : -1) + ' canvas=' + document.querySelectorAll('canvas').length +
        ' ' + vids + ' center=' + (c ? c.tagName + '.' + String(c.className).slice(0, 40) +
        '(op=' + cs.opacity + ',vis=' + cs.visibility + ')' : 'none') +
        ' ' + clerkInfo() + ' storage:' + storageInfo() + ' pending=' + pending() +
        ' kids=[' + kids + '] text="' + text + '"');
    } catch (e) { log(tag + ' snapshot failed: ' + e); }
  }
  [2000, 6000, 12000, 20000, 30000, 45000].forEach(function (ms) {
    setTimeout(function () { snap('t+' + ms / 1000 + 's'); }, ms);
  });
})();
"""

    fun install(webView: WebView) {
        if (!ENABLED) return
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            Log.w(TAG, "DOCUMENT_START_SCRIPT not supported; probe not installed")
            return
        }
        runCatching { WebViewCompat.addDocumentStartJavaScript(webView, SCRIPT, origins) }
            .onSuccess { Log.i(TAG, "Page probe installed for venice.ai pages") }
            .onFailure { Log.w(TAG, "Could not install page probe: ${it.message}") }
    }
}
