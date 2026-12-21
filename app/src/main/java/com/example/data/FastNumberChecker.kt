package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.Keep
import androidx.webkit.WebViewFeature
import com.example.ui.components.BackgroundActiveWebView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

enum class NumberProbeOutcome {
    FRESH,
    USED,
    FALLBACK_WEBVIEW
}

object FastNumberChecker {

    private const val WEBVIEW_CHECK_TIMEOUT_MS = 9500L

    private val slotMutexes = Array(3) { Mutex() }
    private val sharedCookieMutex = Mutex()

    @Keep
    private class HeadlessCheckBridge(
        private val phoneNumber: String,
        private val onSubmittedCb: () -> Unit,
        private val onSomethingWrongCb: () -> Unit,
        private val onResultCb: (Boolean) -> Unit
    ) {
        private val mainHandler = Handler(Looper.getMainLooper())

        @JavascriptInterface
        fun onSubmitted(slotIndex: Int, num: String) {
            if (num == phoneNumber) {
                mainHandler.post { onSubmittedCb() }
            }
        }

        @JavascriptInterface
        fun onSomethingWrong(slotIndex: Int, num: String) {
            if (num == phoneNumber) {
                mainHandler.post { onSomethingWrongCb() }
            }
        }

        @JavascriptInterface
        fun onCheckResult(slotIndex: Int, isFresh: Boolean, num: String) {
            if (num == phoneNumber) {
                mainHandler.post { onResultCb(isFresh) }
            }
        }
    }

    suspend fun probeNumber(
        context: Context,
        phoneNumber: String,
        slotIndex: Int = 0
    ): NumberProbeOutcome {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isEmpty()) return NumberProbeOutcome.USED

        val idx = slotIndex.coerceIn(0, slotMutexes.lastIndex)
        val mutex = if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            slotMutexes[idx]
        } else {
            sharedCookieMutex
        }

        return mutex.withLock {
            runHeadlessWebViewCheck(context.applicationContext, cleanPhone, idx)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun runHeadlessWebViewCheck(
        appContext: Context,
        phoneNumber: String,
        slotIndex: Int
    ): NumberProbeOutcome {
        val resultDeferred = CompletableDeferred<NumberProbeOutcome>()
        val submitted = AtomicBoolean(false)
        val retries = intArrayOf(0)
        var webView: BackgroundActiveWebView? = null
        val pulseHandler = Handler(Looper.getMainLooper())
        val destroyed = AtomicBoolean(false)

        val pulseRunnable = object : Runnable {
            override fun run() {
                if (destroyed.get() || resultDeferred.isCompleted) return
                try {
                    webView?.apply {
                        wakeForBackground()
                        evaluateJavascript("if(window.bgCheckPulse){window.bgCheckPulse();}", null)
                    }
                } catch (_: Throwable) {}
                pulseHandler.postDelayed(this, 250L)
            }
        }

        try {
            withContext(Dispatchers.Main) {
                val slotUa = when (slotIndex) {
                    0 -> "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    1 -> "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"
                    else -> "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                }

                lateinit var wv: BackgroundActiveWebView
                wv = BackgroundActiveWebView(appContext).apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                    }
                    CheckerProfileManager.attachIsolatedProfile(this, slotIndex)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        userAgentString = slotUa
                        loadsImagesAutomatically = false
                        blockNetworkImage = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        useWideViewPort = true
                        loadWithOverviewMode = true
                    }

                    val bridge = HeadlessCheckBridge(
                        phoneNumber = phoneNumber,
                        onSubmittedCb = { submitted.set(true) },
                        onSomethingWrongCb = {
                            if (!resultDeferred.isCompleted && !destroyed.get()) {
                                if (retries[0] < 1) {
                                    retries[0]++
                                    submitted.set(false)
                                    CheckerProfileManager.clearBrowserSlotData(wv, slotIndex, clearDiskCache = true) {
                                        if (!destroyed.get() && !resultDeferred.isCompleted) {
                                            wv.loadUrl(Z.FACEBOOK_IDENTIFY_URL)
                                        }
                                    }
                                } else {
                                    resultDeferred.complete(NumberProbeOutcome.USED)
                                }
                            }
                        },
                        onResultCb = { isFresh ->
                            resultDeferred.complete(
                                if (isFresh) NumberProbeOutcome.FRESH else NumberProbeOutcome.USED
                            )
                        }
                    )
                    addJavascriptInterface(bridge, "BgCheckBridge")

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString()?.lowercase()
                                ?: return super.shouldInterceptRequest(view, request)
                            val pathOnly = reqUrl.substringBefore('?')
                            val isHeavyAsset = pathOnly.endsWith(".png") ||
                                pathOnly.endsWith(".jpg") ||
                                pathOnly.endsWith(".jpeg") ||
                                pathOnly.endsWith(".webp") ||
                                pathOnly.endsWith(".gif") ||
                                pathOnly.endsWith(".svg") ||
                                pathOnly.endsWith(".ico") ||
                                pathOnly.endsWith(".bmp") ||
                                pathOnly.endsWith(".css") ||
                                pathOnly.endsWith(".woff") ||
                                pathOnly.endsWith(".woff2") ||
                                pathOnly.endsWith(".ttf") ||
                                pathOnly.endsWith(".otf") ||
                                pathOnly.endsWith(".eot") ||
                                pathOnly.endsWith(".mp4") ||
                                pathOnly.endsWith(".webm") ||
                                pathOnly.endsWith(".m3u8") ||
                                pathOnly.endsWith(".mov") ||
                                reqUrl.contains("/ajax/bz") ||
                                reqUrl.contains("falco") ||
                                reqUrl.contains("connect.facebook.net")
                            if (isHeavyAsset) {
                                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageCommitVisible(view: WebView?, url: String?) {
                            super.onPageCommitVisible(view, url)
                            handlePageUrl(view, url)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            handlePageUrl(view, url)
                        }

                        private fun handlePageUrl(view: WebView?, url: String?) {
                            if (destroyed.get() || resultDeferred.isCompleted) return
                            if (url.isNullOrBlank() || url == "about:blank") return
                            val lowerUrl = url.lowercase()
                            if (submitted.get() && (
                                    lowerUrl.contains("/recover/") ||
                                        lowerUrl.contains("/checkpoint/") ||
                                        lowerUrl.contains("/login/device-based") ||
                                        lowerUrl.contains("/login/reauth") ||
                                        lowerUrl.contains("recover/initiate") ||
                                        lowerUrl.contains("recover/code")
                                    )
                            ) {
                                resultDeferred.complete(NumberProbeOutcome.USED)
                                return
                            }
                            view?.evaluateJavascript(
                                buildIdentifyScript(slotIndex, phoneNumber, submitted.get()),
                                null
                            )
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            resultDeferred.complete(NumberProbeOutcome.USED)
                            return true
                        }
                    }
                }
                webView = wv
                CheckerProfileManager.clearBrowserSlotData(wv, slotIndex, clearDiskCache = false) {
                    if (!destroyed.get() && !resultDeferred.isCompleted) {
                        wv.wakeForBackground()
                        wv.loadUrl(Z.FACEBOOK_IDENTIFY_URL)
                        pulseHandler.postDelayed(pulseRunnable, 250L)
                    }
                }
            }

            return withTimeoutOrNull(WEBVIEW_CHECK_TIMEOUT_MS) {
                resultDeferred.await()
            } ?: NumberProbeOutcome.USED
        } catch (_: Throwable) {
            return NumberProbeOutcome.USED
        } finally {
            destroyed.set(true)
            withContext(NonCancellable + Dispatchers.Main) {
                pulseHandler.removeCallbacks(pulseRunnable)
                try {
                    webView?.apply {
                        removeJavascriptInterface("BgCheckBridge")
                        stopLoading()
                        loadUrl("about:blank")
                        clearHistory()
                        removeAllViews()
                        destroy()
                    }
                } catch (_: Throwable) {}
            }
        }
    }

    private fun buildIdentifyScript(
        slotIndex: Int,
        phoneNumber: String,
        alreadySubmitted: Boolean
    ): String {
        val initSubmitted = if (alreadySubmitted) "true" else "false"
        val quotedNumber = JSONObject.quote(phoneNumber)
        return """
            (function() {
                try {
                    Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                    Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                    document.hasFocus = function() { return true; };
                } catch (e) {}
                if (window.bgScriptAttached) {
                    if ($initSubmitted) window.bgHasSubmitted = true;
                    if (typeof window.bgCheckPulse === 'function') window.bgCheckPulse();
                    return;
                }
                window.bgScriptAttached = true;
                window.bgHasSubmitted = window.bgHasSubmitted || $initSubmitted;

                var exactNotFound = "the phone number or email address that you've entered doesn't match an account.";
                var partialNotFound = "doesn't match an account";
                var otherNotFound = "no search results";
                var phoneNum = $quotedNumber;

                function setVal(el, val) {
                    var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set ||
                        Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value')?.set;
                    if (setter) setter.call(el, val); else el.value = val;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                }

                function checkStatus() {
                    var href = (window.location && window.location.href ? window.location.href : '').toLowerCase();
                    if (window.bgHasSubmitted && (
                        href.indexOf('/recover/') !== -1 ||
                        href.indexOf('/checkpoint/') !== -1 ||
                        href.indexOf('/login/device-based') !== -1 ||
                        href.indexOf('/login/reauth') !== -1 ||
                        href.indexOf('recover/initiate') !== -1 ||
                        href.indexOf('recover/code') !== -1
                    )) {
                        if (window.BgCheckBridge && !window.bgReported) {
                            window.bgReported = true;
                            window.BgCheckBridge.onCheckResult($slotIndex, false, phoneNum);
                        }
                        return true;
                    }

                    var bodyText = document.body ? (document.body.innerText || '').toLowerCase() : '';
                    if (bodyText.indexOf("something went wrong") !== -1 ||
                        bodyText.indexOf("sorry, something went wrong") !== -1 ||
                        bodyText.indexOf("please try again later") !== -1 ||
                        bodyText.indexOf("you're temporarily blocked") !== -1 ||
                        bodyText.indexOf("misusing this feature") !== -1) {
                        if (window.BgCheckBridge && !window.bgReported) {
                            window.bgReported = true;
                            window.BgCheckBridge.onSomethingWrong($slotIndex, phoneNum);
                        }
                        return true;
                    }

                    var errBox = document.querySelector('#login_identify_search_error_msg, div[role="alert"], div[data-sigil="m_login_notice"], .uiBoxRed, #error_box');
                    var errText = errBox ? (errBox.innerText || '').toLowerCase() : '';
                    if (bodyText.indexOf(exactNotFound) !== -1 ||
                        bodyText.indexOf(partialNotFound) !== -1 ||
                        bodyText.indexOf(otherNotFound) !== -1 ||
                        bodyText.indexOf("your search did not return any results") !== -1 ||
                        bodyText.indexOf("couldn't find your account") !== -1 ||
                        bodyText.indexOf("we couldn't find") !== -1 ||
                        bodyText.indexOf("couldn't find an account") !== -1 ||
                        bodyText.indexOf("didn't match any account") !== -1 ||
                        bodyText.indexOf("no account found") !== -1 ||
                        bodyText.indexOf("no accounts found") !== -1 ||
                        bodyText.indexOf("no account matches") !== -1 ||
                        bodyText.indexOf("unable to find") !== -1 ||
                        bodyText.indexOf("try again with other information") !== -1 ||
                        errText.indexOf(partialNotFound) !== -1 ||
                        errText.indexOf("no search results") !== -1 ||
                        errText.indexOf("couldn't find") !== -1 ||
                        errText.indexOf("no account") !== -1 ||
                        errText.indexOf("invalid") !== -1) {
                        if (window.BgCheckBridge && !window.bgReported) {
                            window.bgReported = true;
                            window.BgCheckBridge.onCheckResult($slotIndex, true, phoneNum);
                        }
                        return true;
                    }

                    var hasRecoverUi = (
                        bodyText.indexOf("choose a way to log in") !== -1 ||
                        bodyText.indexOf("send code via") !== -1 ||
                        bodyText.indexOf("we'll send you a code") !== -1 ||
                        bodyText.indexOf("we found") !== -1 ||
                        bodyText.indexOf("try another way") !== -1 ||
                        bodyText.indexOf("enter your password") !== -1 ||
                        bodyText.indexOf("reset your password") !== -1 ||
                        bodyText.indexOf("is this your account") !== -1 ||
                        bodyText.indexOf("choose your account") !== -1 ||
                        bodyText.indexOf("select your account") !== -1 ||
                        bodyText.indexOf("these accounts matched") !== -1 ||
                        bodyText.indexOf("confirm via") !== -1 ||
                        bodyText.indexOf("log in as") !== -1 ||
                        bodyText.indexOf("account has been disabled") !== -1 ||
                        bodyText.indexOf("your account is locked") !== -1 ||
                        !!document.querySelector('input[name="recover_method"], input[name="cuid"], a[href*="/recover/"], form[action*="/recover/"]')
                    );
                    var hasSearchInput = !!document.querySelector('input[name="email"], input#identify_email');
                    if (hasRecoverUi || (window.bgHasSubmitted && !hasSearchInput && !!document.querySelector('input[type="password"]'))) {
                        if (window.BgCheckBridge && !window.bgReported) {
                            window.bgReported = true;
                            window.BgCheckBridge.onCheckResult($slotIndex, false, phoneNum);
                        }
                        return true;
                    }
                    return false;
                }

                function tick() {
                    if (window.bgReported) return true;
                    if (checkStatus()) return true;

                    if (!window.bgHasSubmitted) {
                        var input = document.querySelector('input[name="email"]') ||
                            document.querySelector('input#identify_email') ||
                            document.querySelector('input[type="tel"]') ||
                            document.querySelector('input[type="text"]');

                        if (input) {
                            window.bgHasSubmitted = true;
                            setVal(input, phoneNum);
                            if (window.BgCheckBridge && typeof window.BgCheckBridge.onSubmitted === 'function') {
                                window.BgCheckBridge.onSubmitted($slotIndex, phoneNum);
                            }

                            var submitBtn = document.querySelector('button[type="submit"]') ||
                                document.querySelector('input[type="submit"]') ||
                                document.querySelector('#did_submit') ||
                                document.querySelector('button[name="did_submit"]');
                            if (submitBtn) {
                                submitBtn.click();
                            } else {
                                var form = input.closest('form');
                                if (form) form.submit();
                            }
                        }
                    }
                    return false;
                }

                window.bgCheckPulse = function() {
                    if (tick() && window.bgFastPoll) {
                        clearInterval(window.bgFastPoll);
                        window.bgFastPoll = null;
                    }
                };

                if (tick()) return;

                try {
                    var bgObs = new MutationObserver(function() {
                        if (window.bgReported) { bgObs.disconnect(); return; }
                        window.bgCheckPulse();
                    });
                    if (document.documentElement) {
                        bgObs.observe(document.documentElement, { childList: true, subtree: true, characterData: true });
                    }
                } catch (e) {}

                if (!window.bgFastPoll) {
                    window.bgFastPoll = setInterval(function() {
                        if (tick()) {
                            clearInterval(window.bgFastPoll);
                            window.bgFastPoll = null;
                        }
                    }, 30);
                }
            })();
        """.trimIndent()
    }
}
