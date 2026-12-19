package com.example.gulfwatch

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Background refresh every hour (Android may delay it a little to save battery).
        val req = PeriodicWorkRequest.Builder(RefreshWorker::class.java, 1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork("hourly_refresh", ExistingPeriodicWorkPolicy.KEEP, req)

        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.addJavascriptInterface(Bridge(), "Android")
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                push(Feed.cachedJson(this@MainActivity))
                reload()
            }
        }
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
    }

    private fun push(json: String?) {
        if (json != null) web.evaluateJavascript("render(${JSONObject.quote(json)})", null)
    }

    private fun reload() {
        Thread {
            try { Feed.refresh(this) } catch (e: Exception) { }
            runOnUiThread { push(Feed.cachedJson(this)) }
        }.start()
    }

    inner class Bridge {
        @JavascriptInterface
        fun open(url: String) {
            if (url.startsWith("https://") || url.startsWith("http://"))
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        @JavascriptInterface
        fun refresh() { runOnUiThread { reload() } }
    }
}
