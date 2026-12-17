package com.taopik.mediadownloader.download

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Fallback for public Instagram/TikTok/Facebook posts when yt-dlp fails:
 * loads the public page in a WebView and captures the media URL the page
 * itself exposes (og:video / <video src> / network .mp4 request).
 * No login, no credential harvesting, no paywall/DRM bypass.
 */
object WebExtractor {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun extractMediaUrl(context: Context, pageUrl: String): String? =
        withContext(Dispatchers.Main) {
            withTimeoutOrNull(25_000) {
                suspendCancellableCoroutine { cont ->
                    val webView = WebView(context)
                    var done = false
                    fun finish(url: String?) {
                        if (done) return; done = true
                        webView.stopLoading(); webView.destroy()
                        if (cont.isActive) cont.resume(url)
                    }
                    webView.settings.javaScriptEnabled = true
                    webView.settings.domStorageEnabled = true
                    webView.settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?, request: WebResourceRequest?,
                        ): android.webkit.WebResourceResponse? {
                            val u = request?.url?.toString() ?: ""
                            if (u.contains(".mp4") && !u.contains("blob:")) finish(u)
                            return super.shouldInterceptRequest(view, request)
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            // Video first; og:image only after a grace
                            // period so a slow <video> isn't beaten by the
                            // thumbnail (X amplify_video_thumb bug).
                            fun probe(allowImage: Boolean) {
                                view?.evaluateJavascript(
                                    """
                                    (function(){
                                      var m=document.querySelector('meta[property="og:video"]')||
                                            document.querySelector('meta[property="og:video:url"]');
                                      if(m&&m.content) return m.content;
                                      var v=document.querySelector('video');
                                      if(v&&(v.currentSrc||v.src)) return v.currentSrc||v.src;
                                      ${if (allowImage)
                                        "var i=document.querySelector('meta[property=\"og:image\"]'); return i?i.content:'';"
                                        else "return '';"}
                                    })()
                                    """.trimIndent(),
                                ) { result ->
                                    val clean = result?.trim('"')?.replace("\\/", "/")
                                    if (!clean.isNullOrBlank() && clean != "null") {
                                        finish(clean)
                                    } else if (!allowImage) {
                                        view.postDelayed({ probe(true) }, 1_500)
                                    }
                                }
                            }
                            probe(false)
                        }
                    }
                    cont.invokeOnCancellation { webView.stopLoading(); webView.destroy() }
                    webView.loadUrl(pageUrl)
                }
            }
        }
}
