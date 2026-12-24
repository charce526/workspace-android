package cn.xzbim.workspace.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlContrastTest {
    private fun assertContrast(a: Color, b: Color, minimum: Float) {
        val x = a.luminance()
        val y = b.luminance()
        val ratio = (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
        assertTrue("$a vs $b has contrast $ratio, expected at least $minimum", ratio >= minimum)
    }

    private fun checkPalette(
        surface: Color, variant: Color, thumb: Color, border: Color,
        primary: Color, onPrimary: Color
    ) {
        for (background in listOf(surface, variant)) {
            assertContrast(border, background, 3f)
            assertContrast(primary, background, 3f)
        }
        assertContrast(thumb, variant, 4.5f)
        assertContrast(onPrimary, primary, 4.5f)
    }

    @Test fun darkControls() = checkPalette(
        SurfaceDark, SurfaceVariantDark, OnSurfaceDark, OnSurfaceVariantDark, PrimaryDark, OnPrimaryDark
    )

    @Test fun lightControls() = checkPalette(
        SurfaceLight, SurfaceVariantLight, OnSurfaceLight, OnSurfaceVariantLight, PrimaryLight, OnPrimaryLight
    )
}
