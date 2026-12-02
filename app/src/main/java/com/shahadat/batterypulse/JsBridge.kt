package com.shahadat.batterypulse

import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject

/**
 * Exposed to the page as `ksu`, the same name the KernelSU WebUI API used, so the
 * original WebUI code runs unchanged: ksu.spawn / ksu.exec / ksu.getPackagesInfo,
 * plus a few BatteryPulse extras (dataDir, scriptDir, rootState, retryRoot).
 * The WebView only ever loads the bundled page, never anything from the network.
 */
class JsBridge(private val context: Context, private val web: WebView) {

    @JavascriptInterface
    fun dataDir(): String = Hub.dataDir

    @JavascriptInterface
    fun scriptDir(): String = Hub.scriptDir

    @JavascriptInterface
    fun rootState(): String = Hub.shell.mode

    @JavascriptInterface
    fun retryRoot() {
        Hub.shell.retryRoot()
    }

    @JavascriptInterface
    fun spawn(command: String, args: String, options: String, callback: String) {
        Hub.shell.submit(command) { out ->
            deliver(
                "try{var c=window[${q(callback)}];if(c){c.stdout.emit('data',${q(out)});c.emit('exit',0)}}catch(e){}"
            )
        }
    }

    @JavascriptInterface
    fun exec(command: String, options: String, callback: String) {
        Hub.shell.submit(command) { out ->
            deliver(
                "try{var f=window[${q(callback)}];if(typeof f==='function')f(0,${q(out)},'')}catch(e){}"
            )
        }
    }

    @JavascriptInterface
    fun getPackagesInfo(json: String): String {
        val result = JSONArray()
        try {
            val pm = context.packageManager
            val names = JSONArray(json)
            for (i in 0 until names.length()) {
                val pkg = names.getString(i)
                try {
                    @Suppress("DEPRECATION")
                    val info = pm.getApplicationInfo(pkg, 0)
                    result.put(
                        JSONObject()
                            .put("packageName", pkg)
                            .put("appLabel", pm.getApplicationLabel(info).toString())
                    )
                } catch (_: Exception) {
                    // not installed (any more): the page falls back to the package name
                }
            }
        } catch (_: Exception) {
        }
        return result.toString()
    }

    private fun deliver(js: String) {
        try {
            web.post {
                try {
                    web.evaluateJavascript(js, null)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun q(s: String): String =
        JSONObject.quote(s).replace("\u2028", "\\u2028").replace("\u2029", "\\u2029")
}
