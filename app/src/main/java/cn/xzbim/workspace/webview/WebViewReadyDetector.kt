package cn.xzbim.workspace.webview

import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * NocoBase Web App 可用状态检测器（通过 DOM 特征节点、title 与 React #root 节点长度检测页面可用就绪状态）
 */
class WebViewReadyDetector {

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    fun reset() {
        _isReady.value = false
    }

    fun checkReadiness(webView: WebView?, onReady: (() -> Unit)? = null) {
        if (webView == null || _isReady.value) return

        val jsCode = """
            (function() {
                try {
                    var title = document.title || '';
                    var root = document.querySelector('#root') || document.querySelector('#app');
                    var rootLen = root ? root.innerHTML.length : 0;
                    var bodyLen = document.body ? document.body.innerHTML.length : 0;
                    return (title !== 'Loading...' && title.trim() !== '' && rootLen > 300) || bodyLen > 1000;
                } catch(e) {
                    return false;
                }
            })();
        """.trimIndent()

        webView.evaluateJavascript(jsCode) { result ->
            if (result == "true") {
                _isReady.value = true
                onReady?.invoke()
            }
        }
    }
}
