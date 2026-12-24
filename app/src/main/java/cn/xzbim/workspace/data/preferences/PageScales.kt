package cn.xzbim.workspace.data.preferences

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey

/** A missing override follows future global changes, even when both values currently match. */
data class PageScales(
    val global: Int = 100,
    private val overrides: Map<String, Int> = emptyMap()
) {
    fun overrideFor(id: String): Int? = overrides[id]
    fun effective(id: String): Int = overrideFor(id) ?: global

    companion object {
        val range = 60..130 step 5
        private val globalKey = intPreferencesKey("page_scale_default")
        private const val PREFIX = "page_scale_workspace_"

        fun read(prefs: Preferences): PageScales {
            val global = prefs[globalKey]?.takeIf { it in range } ?: 100
            val overrides = buildMap {
                for ((key, value) in prefs.asMap()) {
                    if (key.name.startsWith(PREFIX) && value is Int && value in range) {
                        put(key.name.removePrefix(PREFIX), value)
                    }
                }
            }
            return PageScales(global, overrides)
        }

        fun write(prefs: MutablePreferences, workspaceId: String?, percent: Int?) {
            require(percent == null || percent in range)
            if (workspaceId == null) {
                prefs[globalKey] = requireNotNull(percent)
            } else {
                val key = intPreferencesKey(PREFIX + workspaceId)
                if (percent == null) prefs.remove(key) else prefs[key] = percent
            }
        }
    }
}
