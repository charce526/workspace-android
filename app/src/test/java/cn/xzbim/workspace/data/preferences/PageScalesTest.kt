package cn.xzbim.workspace.data.preferences

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageScalesTest {
    private val prefs = mutablePreferencesOf()
    private fun read() = PageScales.read(prefs.toPreferences())

    @Test fun newSpacesFollowGlobal() {
        assertEquals(100, read().effective("a"))
        PageScales.write(prefs, null, 85)
        assertEquals(85, read().effective("a"))
        assertNull(read().overrideFor("a"))
    }

    @Test fun equalOverrideStaysIndependentUntilRemoved() {
        PageScales.write(prefs, "a", 100)
        PageScales.write(prefs, null, 75)
        assertEquals(100, read().effective("a"))
        assertEquals(75, read().effective("b"))
        PageScales.write(prefs, "a", null)
        assertNull(read().overrideFor("a"))
        assertEquals(75, read().effective("a"))
    }

    @Test fun deletingOneOverridePreservesTheOthers() {
        PageScales.write(prefs, "a", 60)
        PageScales.write(prefs, "b", 130)
        PageScales.write(prefs, "a", null)
        assertEquals(130, read().effective("b"))
        assertEquals(100, read().effective("a"))
    }

    @Test fun invalidStoredValuesFallBackSafely() {
        prefs[intPreferencesKey("page_scale_default")] = 0
        prefs[intPreferencesKey("page_scale_workspace_a")] = 81
        assertEquals(100, read().effective("a"))
        assertNull(read().overrideFor("a"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedSteps() {
        PageScales.write(prefs, null, 82)
    }
}
