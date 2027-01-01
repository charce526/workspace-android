package cn.xzbim.workspace.ui.launch

import org.junit.Assert.assertEquals
import org.junit.Test

class LogoContrastAnalyzerTest {

    @Test
    fun transparentWhiteLogoOnLightBgGetsDarkBackdrop() {
        val style = LogoContrastAnalyzer.chooseBackdrop(
            hasTransparency = true,
            avgForegroundLuminance = 0.95f,
            backgroundLuminance = 0.98f
        )
        assertEquals(LogoBackdropStyle.DARK, style)
    }

    @Test
    fun transparentDarkLogoOnDarkBgGetsLightBackdrop() {
        val style = LogoContrastAnalyzer.chooseBackdrop(
            hasTransparency = true,
            avgForegroundLuminance = 0.08f,
            backgroundLuminance = 0.05f
        )
        assertEquals(LogoBackdropStyle.LIGHT, style)
    }

    @Test
    fun highContrastOrOpaqueLogoNeedsNoBackdrop() {
        assertEquals(
            LogoBackdropStyle.NONE,
            LogoContrastAnalyzer.chooseBackdrop(
                hasTransparency = true,
                avgForegroundLuminance = 0.1f,
                backgroundLuminance = 0.98f
            )
        )
        assertEquals(
            LogoBackdropStyle.NONE,
            LogoContrastAnalyzer.chooseBackdrop(
                hasTransparency = false,
                avgForegroundLuminance = 0.95f,
                backgroundLuminance = 0.98f
            )
        )
    }

    @Test
    fun scalesSmallWideLogoUpToMinWidthProportionally() {
        val (w, h) = WorkspaceLaunchLogoSpec.computeDisplaySizeDp(180, 45, density = 3f)
        assertEquals(140f, w, 0.01f)
        assertEquals(35f, h, 0.01f)
    }

    @Test
    fun capsSquareAndOversizedLogosAtMaxBoundsProportionally() {
        val (sqW, sqH) = WorkspaceLaunchLogoSpec.computeDisplaySizeDp(90, 90, density = 3f)
        assertEquals(64f, sqW, 0.01f)
        assertEquals(64f, sqH, 0.01f)

        val (bigW, bigH) = WorkspaceLaunchLogoSpec.computeDisplaySizeDp(1200, 300, density = 3f)
        assertEquals(220f, bigW, 0.01f)
        assertEquals(55f, bigH, 0.01f)
    }
}
