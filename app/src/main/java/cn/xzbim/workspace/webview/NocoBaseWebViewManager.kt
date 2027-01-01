package cn.xzbim.workspace.webview

import android.annotation.SuppressLint
import android.content.pm.ApplicationInfo
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView

/**
 * WebView 设置与安全性配置管理器（开启 Content/File Access 及 MixedContent 支持 HTML5 文件与图片上传）
 */
object NocoBaseWebViewManager {

    @SuppressLint("SetJavaScriptEnabled")
    fun configureSettings(webView: WebView) {
        val settings = webView.settings

        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(true)

        // 关闭宽视口，避免网页自带的 viewport 覆盖 setInitialScale
        settings.useWideViewPort = false
        settings.loadWithOverviewMode = true

        // 允许双指缩放，但隐藏原生缩放按钮
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false

        // 初始缩放为 55%，可改为 65 / 75 微调
        webView.setInitialScale(180)

        settings.allowFileAccess = false
        settings.allowFileAccessFromFileURLs = false
        settings.allowUniversalAccessFromFileURLs = false
        settings.allowContentAccess = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        val context = webView.context
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        WebView.setWebContentsDebuggingEnabled(isDebuggable)
    }
}
