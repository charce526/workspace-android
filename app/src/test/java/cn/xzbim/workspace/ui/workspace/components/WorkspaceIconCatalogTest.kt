package cn.xzbim.workspace.ui.workspace.components

import cn.xzbim.workspace.data.local.mapper.toDomainModel
import cn.xzbim.workspace.data.local.mapper.toEntity
import cn.xzbim.workspace.data.model.Workspace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceIconCatalogTest {

    @Test
    fun allBuiltInKeysAreUniqueAndIncludeDefault() {
        val keys = WorkspaceIconCatalog.options.map { it.key }
        assertTrue(keys.size >= 36)
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(Workspace.DEFAULT_ICON_KEY in keys)
    }

    @Test
    fun resolvesKnownAndFallsBackForUnknownKeys() {
        assertEquals("engineering", WorkspaceIconCatalog.resolve("engineering").key)
        assertEquals("business", WorkspaceIconCatalog.resolve("  business  ").key)
        assertEquals(Workspace.DEFAULT_ICON_KEY, WorkspaceIconCatalog.resolve(null).key)
        assertEquals(Workspace.DEFAULT_ICON_KEY, WorkspaceIconCatalog.resolve("").key)
        assertEquals(Workspace.DEFAULT_ICON_KEY, WorkspaceIconCatalog.resolve("non_existent_icon").key)
    }

    @Test
    fun colorCanBeChangedOrResetWithoutChangingIcon() {
        with(WorkspaceIconCatalog) {
            val key = encode("engineering", "00aaff")
            assertEquals("00AAFF", colorHex(key))
            assertEquals("engineering", resolve(key).key)
            assertEquals("engineering", encode(key, ""))
            assertEquals(null, colorHex("engineering"))
            assertEquals(null, colorHex("engineering#ZZZZZZ"))
        }
    }

    @Test
    fun workspaceMapperPreservesIconKey() {
        val model = Workspace(
            id = "ws-1",
            name = "工程管理",
            serverUrl = "https://nb.example.com",
            username = "admin",
            iconKey = "engineering#0088FF"
        )
        val roundTrip = model.toEntity().toDomainModel()
        assertEquals("engineering#0088FF", roundTrip.iconKey)
    }
}
