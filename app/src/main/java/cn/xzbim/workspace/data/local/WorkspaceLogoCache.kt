package cn.xzbim.workspace.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import cn.xzbim.workspace.network.NocoBaseApiClient
import java.io.File
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * NocoBase 实例 Logo 本地磁盘与内存缓存（按标准化 serverUrl 共享存储，同实例多账号共用，避免重复下载）
 */
class WorkspaceLogoCache(private val cacheDir: File) {

    constructor(context: Context) : this(File(context.filesDir, DIR_NAME))

    private val memoryCache = ConcurrentHashMap<String, Bitmap>()

    companion object {
        private const val DIR_NAME = "workspace_logos"
        private const val IMAGE_EXT = ".img"
        private const val URL_EXT = ".url"
        private const val META_EXT = ".meta"
        private const val META_VERSION = "v3"

        private val BACKOFF_STEPS_MS = longArrayOf(
            60_000L,      // 第 1 次失败：1 分钟后重试
            300_000L,     // 第 2 次失败：5 分钟后重试
            1_800_000L,   // 第 3 次失败：30 分钟后重试
            7_200_000L,   // 第 4 次失败：2 小时后重试
            86_400_000L   // 第 5 次及以上：24 小时后重试
        )

        internal fun backoffDelayMs(failureCount: Int): Long {
            if (failureCount <= 0) return 0L
            val index = (failureCount - 1).coerceAtMost(BACKOFF_STEPS_MS.lastIndex)
            return BACKOFF_STEPS_MS[index]
        }

        internal fun cacheKeyForServerUrl(serverUrl: String): String {
            val normalized = NocoBaseApiClient.normalizeServerUrl(serverUrl)
            // 仅规范化协议、域名和默认端口，保留实例路径大小写。
            return digestOf(normalized.toHttpUrlOrNull()?.toString()?.trimEnd('/') ?: normalized)
        }

        private fun digestOf(normalized: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }

    data class FailureState(
        val failureCount: Int,
        val nextRetryAtMs: Long
    )

    // 压缩文件大小无法反映解码后的内存占用，先读取尺寸再采样。
    private inline fun decodeSampled(decode: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(options)
        val edge = maxOf(options.outWidth, options.outHeight)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (edge.toLong() > 1024L * options.inSampleSize) options.inSampleSize *= 2
        return decode(options)
    }

    private fun imageFile(serverUrl: String): File {
        return File(cacheDir, cacheKeyForServerUrl(serverUrl) + IMAGE_EXT)
    }

    private fun urlFile(serverUrl: String): File {
        return File(cacheDir, cacheKeyForServerUrl(serverUrl) + URL_EXT)
    }

    private fun metaFile(serverUrl: String): File {
        return File(cacheDir, cacheKeyForServerUrl(serverUrl) + META_EXT)
    }

    /**
     * 快速读取内存缓存（供首帧同步展示，无磁盘 IO 阻塞）
     */
    fun getCachedBitmapInMemory(serverUrl: String): Bitmap? {
        if (serverUrl.isBlank()) return null
        val key = cacheKeyForServerUrl(serverUrl)
        return memoryCache[key]?.takeIf { !it.isRecycled }
    }

    /**
     * 读取缓存的 Logo 位图（先查内存，再读磁盘并回填内存）
     */
    fun loadBitmap(serverUrl: String): Bitmap? {
        if (serverUrl.isBlank()) return null
        val key = cacheKeyForServerUrl(serverUrl)
        memoryCache[key]?.takeIf { !it.isRecycled }?.let { return it }
        val file = imageFile(serverUrl)
        if (!file.isFile || file.length() <= 0L) return null
        val bitmap = try {
            decodeSampled { BitmapFactory.decodeFile(file.absolutePath, it) }
        } catch (_: Exception) {
            null
        } ?: return null
        memoryCache[key] = bitmap
        return bitmap
    }

    private fun cachedSourceDigest(serverUrl: String): String? {
        if (serverUrl.isBlank()) return null
        val file = urlFile(serverUrl)
        if (!file.isFile) return null
        return try {
            file.readText(Charsets.UTF_8).trim().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun matchesLogoUrl(serverUrl: String, logoUrl: String): Boolean =
        cachedSourceDigest(serverUrl) == digestOf(logoUrl)

    fun hasCachedImage(serverUrl: String): Boolean {
        if (serverUrl.isBlank()) return false
        val file = imageFile(serverUrl)
        return file.isFile && file.length() > 0L
    }

    fun getFailureState(serverUrl: String): FailureState? {
        if (serverUrl.isBlank()) return null
        val file = metaFile(serverUrl)
        if (!file.isFile) return null
        return try {
            val parts = file.readText(Charsets.UTF_8).trim().split("|")
            if (parts.size != 3 || parts[0] != META_VERSION) return null
            val count = parts[1].toIntOrNull() ?: return null
            val nextRetryAt = parts[2].toLongOrNull() ?: return null
            if (count <= 0) null else FailureState(count, nextRetryAt)
        } catch (_: Exception) {
            null
        }
    }

    fun shouldAttemptFetch(serverUrl: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (serverUrl.isBlank()) return false
        val state = getFailureState(serverUrl) ?: return true
        return nowMs >= state.nextRetryAtMs
    }

    fun recordFetchFailure(serverUrl: String, nowMs: Long = System.currentTimeMillis()): FailureState? {
        if (serverUrl.isBlank()) return null
        val nextCount = (getFailureState(serverUrl)?.failureCount ?: 0) + 1
        val nextRetryAt = nowMs + backoffDelayMs(nextCount)
        return try {
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }
            val target = metaFile(serverUrl)
            val tmp = File(cacheDir, target.name + ".tmp")
            tmp.writeText("$META_VERSION|$nextCount|$nextRetryAt", Charsets.UTF_8)
            if (target.exists()) {
                target.delete()
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            FailureState(nextCount, nextRetryAt)
        } catch (_: Exception) {
            null
        }
    }

    fun clearFailureState(serverUrl: String) {
        if (serverUrl.isBlank()) return
        try {
            metaFile(serverUrl).delete()
        } catch (_: Exception) {
        }
    }

    /**
     * 校验并原子保存 Logo 字节与对应 URL 元数据
     */
    fun saveLogoBytes(serverUrl: String, logoUrl: String, bytes: ByteArray): Boolean {
        if (serverUrl.isBlank() || bytes.isEmpty()) return false
        val bitmap = try {
            decodeSampled { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }
        } catch (_: Exception) {
            null
        }
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
            return false
        }
        return saveValidated(serverUrl, logoUrl, bytes, bitmap)
    }

    internal fun saveRawForTest(serverUrl: String, logoUrl: String, bytes: ByteArray): Boolean {
        if (serverUrl.isBlank() || bytes.isEmpty()) return false
        return writeAtomically(serverUrl, logoUrl, bytes)
    }

    private fun saveValidated(serverUrl: String, logoUrl: String, bytes: ByteArray, bitmap: Bitmap): Boolean {
        if (!writeAtomically(serverUrl, logoUrl, bytes)) return false
        clearFailureState(serverUrl)
        memoryCache[cacheKeyForServerUrl(serverUrl)] = bitmap
        return true
    }

    private fun writeAtomically(serverUrl: String, logoUrl: String, bytes: ByteArray): Boolean {
        return try {
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }
            val targetImg = imageFile(serverUrl)
            val tmpImg = File(cacheDir, targetImg.name + ".tmp")
            tmpImg.writeBytes(bytes)
            if (targetImg.exists()) {
                targetImg.delete()
            }
            if (!tmpImg.renameTo(targetImg)) {
                tmpImg.copyTo(targetImg, overwrite = true)
                tmpImg.delete()
            }

            val targetUrl = urlFile(serverUrl)
            val tmpUrl = File(cacheDir, targetUrl.name + ".tmp")
            tmpUrl.writeText(digestOf(logoUrl), Charsets.UTF_8)
            if (targetUrl.exists()) {
                targetUrl.delete()
            }
            if (!tmpUrl.renameTo(targetUrl)) {
                tmpUrl.copyTo(targetUrl, overwrite = true)
                tmpUrl.delete()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearLogo(serverUrl: String) {
        if (serverUrl.isBlank()) return
        memoryCache.remove(cacheKeyForServerUrl(serverUrl))
        try {
            imageFile(serverUrl).delete()
            urlFile(serverUrl).delete()
            metaFile(serverUrl).delete()
        } catch (_: Exception) {
        }
    }
}
