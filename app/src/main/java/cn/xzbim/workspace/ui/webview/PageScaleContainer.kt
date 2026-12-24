package cn.xzbim.workspace.ui.webview

import android.view.ViewGroup
import android.webkit.WebView
import cn.xzbim.workspace.data.preferences.PageScales
import kotlin.math.roundToInt

/** Keep the native viewport fixed while giving the page more layout space. */
internal class PageScaleContainer(private val page: WebView) : ViewGroup(page.context) {
    init {
        addView(page)
        page.pivotX = 0f
        page.pivotY = 0f
    }

    var percent: Int = 100
        set(value) {
            val clamped = value.coerceIn(PageScales.range.first, PageScales.range.last)
            if (field == clamped) return
            field = clamped
            requestLayout()
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        val scale = percent / 100f
        page.measure(
            MeasureSpec.makeMeasureSpec((width / scale).roundToInt(), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec((height / scale).roundToInt(), MeasureSpec.EXACTLY)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        // Native child transforms also map touch events back to page coordinates.
        page.scaleX = percent / 100f
        page.scaleY = percent / 100f
        page.layout(0, 0, page.measuredWidth, page.measuredHeight)
    }
}
