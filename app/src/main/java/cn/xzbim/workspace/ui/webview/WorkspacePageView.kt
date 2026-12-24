package cn.xzbim.workspace.ui.webview

import android.content.Context
import android.os.Build
import android.webkit.WebView

internal class WorkspacePageView(context: Context) : WebView(context) {
    private var readingScreenPosition = false

    override fun getLocationInWindow(location: IntArray) {
        super.getLocationInWindow(location)
        if (readingScreenPosition || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val viewport = parent as? PageScaleContainer ?: return
        if (scaleY >= 1f || viewport.height <= 0) return

        // Chromium's AwDisplayCutoutController adds the unscaled height to this Y.
        // Anchor that sum to the rendered bottom so the extra layout height isn't
        // treated as an obscured viewport. Real keyboard/window overlap still counts.
        location[1] -= (height - viewport.height).coerceAtLeast(0)
    }

    override fun getLocationOnScreen(location: IntArray) {
        // Android derives screen positions from getLocationInWindow. Keep the real
        // origin for screen-space consumers such as text handles and popup anchors.
        readingScreenPosition = true
        try {
            super.getLocationOnScreen(location)
        } finally {
            readingScreenPosition = false
        }
    }
}
