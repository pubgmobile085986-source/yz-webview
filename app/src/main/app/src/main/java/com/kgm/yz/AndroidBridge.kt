package com.kgm.yz

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.TypedValue
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var webView: WebView? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val msg = "${throwable.javaClass.simpleName}: ${throwable.message}\n\n" +
                throwable.stackTrace.take(6).joinToString("\n") { it.toString() }
            runOnUiThread { showError(msg) }
        }

        try {
            tts = TextToSpeech(this) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val trResult = tts?.setLanguage(Locale("tr", "TR"))
                    ttsReady = trResult != TextToSpeech.LANG_MISSING_DATA &&
                        trResult != TextToSpeech.LANG_NOT_SUPPORTED
                }
            }

            val wv = WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.cacheMode = WebSettings.LOAD_DEFAULT

                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            showError("WebView Hatası (${error?.errorCode}): ${error?.description}")
                        }
                    }
                }

                addJavascriptInterface(AndroidBridge(this@MainActivity), "AndroidBridge")
                loadUrl("file:///android_asset/index.html")
            }

            webView = wv
            setContentView(wv)
        } catch (e: Exception) {
            val msg = "${e.javaClass.simpleName}: ${e.message}\n\n" +
                e.stackTrace.take(6).joinToString("\n") { it.toString() }
            showError(msg)
        }
    }

    private fun showError(message: String) {
        val textView = TextView(this).apply {
            text = "HATA:\n\n$message"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1A0000"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(32, 48, 32, 48)
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#1A0000"))
            addView(textView)
        }
        setContentView(scroll)
    }

    fun speak(text: String) {
        if (ttsReady && text.isNotBlank()) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yz_utt")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        webView?.destroy()
        super.onDestroy()
    }
}
