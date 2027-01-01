package cn.xzbim.workspace.network

import cn.xzbim.workspace.data.local.WorkspaceLogoCache
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NocoBaseBrandingServiceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun extractsLogoFromObjectArrayStringAndOptions() {
        val fromObject = """{"data":{"id":1,"logo":{"url":"/storage/uploads/logo.png"}}}"""
        assertEquals("/storage/uploads/logo.png", NocoBaseBrandingService.extractRawLogoUrl(fromObject))

        val fromPreview = """{"data":{"logo":{"preview":"https://cdn.example.com/p.png"}}}"""
        assertEquals("https://cdn.example.com/p.png", NocoBaseBrandingService.extractRawLogoUrl(fromPreview))

        val fromArray = """{"data":{"logo":[{"id":1,"url":"/storage/uploads/arr.png"}]}}"""
        assertEquals("/storage/uploads/arr.png", NocoBaseBrandingService.extractRawLogoUrl(fromArray))

        val fromString = """{"data":{"logo":"https://example.com/direct.png"}}"""
        assertEquals("https://example.com/direct.png", NocoBaseBrandingService.extractRawLogoUrl(fromString))

        val fromOptions = """{"data":{"options":{"logo":{"url":"/assets/brand.webp"}}}}"""
        assertEquals("/assets/brand.webp", NocoBaseBrandingService.extractRawLogoUrl(fromOptions))

        assertNull(NocoBaseBrandingService.extractRawLogoUrl("""{"data":{"id":1,"logo":null}}"""))
        assertNull(NocoBaseBrandingService.extractRawLogoUrl("not-json"))
    }

    @Test
    fun resolvesRelativeSubpathAbsoluteAndRejectsUnsafeSchemes() {
        val rootRelative = NocoBaseBrandingService.resolveLogoCandidates(
            "/storage/uploads/logo.png",
            "https://nb.example.com"
        )
        assertEquals(listOf("https://nb.example.com/storage/uploads/logo.png"), rootRelative)

        val subpathRelative = NocoBaseBrandingService.resolveLogoCandidates(
            "/storage/uploads/logo.png",
            "https://nb.example.com/app"
        )
        assertEquals(
            listOf(
                "https://nb.example.com/storage/uploads/logo.png",
                "https://nb.example.com/app/storage/uploads/logo.png"
            ),
            subpathRelative
        )

        val bareRelative = NocoBaseBrandingService.resolveLogoCandidates(
            "storage/uploads/logo.png",
            "https://nb.example.com/app"
        )
        assertEquals(listOf("https://nb.example.com/app/storage/uploads/logo.png"), bareRelative)

        val protocolRelative = NocoBaseBrandingService.resolveLogoCandidates(
            "//cdn.example.com/logo.png",
            "https://nb.example.com"
        )
        assertEquals(listOf("https://cdn.example.com/logo.png"), protocolRelative)

        assertTrue(
            NocoBaseBrandingService.resolveLogoCandidates("file:///etc/passwd", "https://nb.example.com").isEmpty()
        )
        assertTrue(
            NocoBaseBrandingService.resolveLogoCandidates("javascript:alert(1)", "https://nb.example.com").isEmpty()
        )
    }

    @Test
    fun decodesBase64DataUri() {
        val dataUri = "data:image/png;base64,iVBORw0KGgo="
        val candidates = NocoBaseBrandingService.resolveLogoCandidates(dataUri, "https://nb.example.com")
        assertEquals(listOf(dataUri), candidates)
        val decoded = NocoBaseBrandingService.decodeBase64DataUri(dataUri)
        assertArrayEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10), decoded)
    }

    @Test
    fun cacheSharesLogoAcrossEquivalentServerUrls() {
        val cache = WorkspaceLogoCache(tempFolder.newFolder("logos"))
        val urlA = "https://NB.Example.com/app/"
        val urlB = "https://nb.example.com/app"
        val urlOther = "https://other.example.com/app"

        assertEquals(
            WorkspaceLogoCache.cacheKeyForServerUrl(urlA),
            WorkspaceLogoCache.cacheKeyForServerUrl(urlB)
        )

        assertFalse(cache.hasCachedImage(urlA))
        assertTrue(cache.saveRawForTest(urlA, "/storage/uploads/a.png", byteArrayOf(1, 2, 3, 4)))
        assertTrue(cache.hasCachedImage(urlB))
        assertTrue(cache.matchesLogoUrl(urlB, "/storage/uploads/a.png"))
        assertFalse(cache.matchesLogoUrl(urlB, "/storage/uploads/b.png"))
        assertFalse(cache.hasCachedImage("https://nb.example.com/App"))
        assertFalse(cache.hasCachedImage(urlOther))

        cache.clearLogo(urlB)
        assertFalse(cache.hasCachedImage(urlA))
        assertFalse(cache.matchesLogoUrl(urlA, "/storage/uploads/a.png"))
    }

    @Test
    fun failureBackoffExtendsIntervalAndRespectsCooldown() {
        val cache = WorkspaceLogoCache(tempFolder.newFolder("logos-backoff"))
        val url = "https://nb.example.com"
        val t0 = 1_000_000L

        assertTrue(cache.shouldAttemptFetch(url, t0))
        assertNull(cache.getFailureState(url))

        val f1 = cache.recordFetchFailure(url, t0)!!
        assertEquals(1, f1.failureCount)
        assertEquals(t0 + 60_000L, f1.nextRetryAtMs)
        assertFalse(cache.shouldAttemptFetch(url, t0 + 59_999L))
        assertTrue(cache.shouldAttemptFetch(url, t0 + 60_000L))

        val f2 = cache.recordFetchFailure(url, t0 + 60_000L)!!
        assertEquals(2, f2.failureCount)
        assertEquals(t0 + 60_000L + 300_000L, f2.nextRetryAtMs)
        assertFalse(cache.shouldAttemptFetch(url, t0 + 60_000L + 299_999L))

        assertEquals(1_800_000L, WorkspaceLogoCache.backoffDelayMs(3))
        assertEquals(7_200_000L, WorkspaceLogoCache.backoffDelayMs(4))
        assertEquals(86_400_000L, WorkspaceLogoCache.backoffDelayMs(5))
        assertEquals(86_400_000L, WorkspaceLogoCache.backoffDelayMs(10))

        cache.clearFailureState(url)
        assertNull(cache.getFailureState(url))
        assertTrue(cache.shouldAttemptFetch(url, t0))
    }

    @Test
    fun resolvesRedirectLocationsSafely() {
        val service = NocoBaseBrandingService()
        assertEquals(
            "https://cdn.example.com/signed/logo.png?sig=abc",
            service.resolveRedirectUrl(
                "https://nb.example.com/api/attachments:download/1",
                "https://cdn.example.com/signed/logo.png?sig=abc"
            )
        )
        assertEquals(
            "https://nb.example.com/storage/uploads/logo.png",
            service.resolveRedirectUrl(
                "https://nb.example.com/api/attachments:download/1",
                "/storage/uploads/logo.png"
            )
        )
        assertNull(
            service.resolveRedirectUrl(
                "https://nb.example.com/api/attachments:download/1",
                "file:///etc/passwd"
            )
        )
        assertNull(
            service.resolveRedirectUrl(
                "https://nb.example.com/api/attachments:download/1",
                " "
            )
        )
    }
}
