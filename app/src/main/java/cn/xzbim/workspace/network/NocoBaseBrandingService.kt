package cn.xzbim.workspace.network

import cn.xzbim.workspace.security.WebUrlPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.Base64
import java.util.concurrent.TimeUnit

data class FetchedLogo(
    val sourceUrl: String,
    val bytes: ByteArray
)

/**
 * NocoBase 2.0+ 系统品牌 Logo 获取服务（通过 /api/systemSettings:get/1?appends=logo 获取并安全下载）
 */
class NocoBaseBrandingService {

    companion object {
        private const val MAX_LOGO_BYTES = 2 * 1024 * 1024 // 2 MB

        private val publicImageClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                // Public image fetch never sends Authorization headers, so redirects are safe for CDN/OSS.
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }

        /**
         * 从 NocoBase systemSettings 响应 JSON 中提取原始 logo 字段值（支持对象、数组、字符串及 options.logo）
         */
        internal fun extractRawLogoUrl(responseBody: String): String? {
            if (responseBody.isBlank()) return null
            val root = try {
                JSONObject(responseBody)
            } catch (_: Exception) {
                return null
            }
            val data = root.optJSONObject("data") ?: root
            return extractLogoField(data.opt("logo"))
                ?: extractLogoField(data.optJSONObject("options")?.opt("logo"))
        }

        private fun extractLogoField(node: Any?): String? {
            return when (node) {
                is String -> node.trim().takeIf { it.isNotBlank() }
                is JSONObject -> {
                    val url = node.optString("url").trim()
                    if (url.isNotBlank()) return url
                    val preview = node.optString("preview").trim()
                    preview.takeIf { it.isNotBlank() }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        val candidate = extractLogoField(node.opt(i))
                        if (!candidate.isNullOrBlank()) return candidate
                    }
                    null
                }
                else -> null
            }
        }

        /**
         * 将 NocoBase 返回的 logo 字段解析为候选下载地址列表（仅允许 http/https 或 data:image base64）
         */
        internal fun resolveLogoCandidates(rawUrl: String, serverUrl: String): List<String> {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return emptyList()

            if (trimmed.startsWith("data:image/", ignoreCase = true) && trimmed.contains(";base64,", ignoreCase = true)) {
                return listOf(trimmed)
            }

            if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                return listOf(trimmed)
            }

            // 拒绝非 http(s) 协议（如 file://、javascript:）
            if (Regex("^[A-Za-z][A-Za-z0-9+.-]*:").containsMatchIn(trimmed)) {
                return emptyList()
            }

            val normalizedServer = NocoBaseApiClient.normalizeServerUrl(serverUrl)
            val candidates = LinkedHashSet<String>()

            if (trimmed.startsWith("//")) {
                val scheme = try {
                    URI(normalizedServer).scheme ?: "https"
                } catch (_: Exception) {
                    "https"
                }
                candidates.add("$scheme:$trimmed")
            } else if (trimmed.startsWith("/")) {
                try {
                    val baseUri = URI("$normalizedServer/")
                    val resolvedRoot = baseUri.resolve(trimmed).toString()
                    candidates.add(resolvedRoot)
                } catch (_: Exception) {
                }
                // 兼容部署在子路径下、但附件路径未带子路径前缀的情况
                candidates.add("$normalizedServer$trimmed")
            } else {
                candidates.add("$normalizedServer/$trimmed")
            }

            return candidates.toList()
        }

        internal fun decodeBase64DataUri(dataUri: String): ByteArray? {
            if (!dataUri.startsWith("data:image/", ignoreCase = true)) return null
            val markerIndex = dataUri.indexOf(";base64,", ignoreCase = true)
            if (markerIndex == -1) return null
            val payload = dataUri.substring(markerIndex + ";base64,".length).trim()
            if (payload.isBlank() || payload.length > ((MAX_LOGO_BYTES + 2) / 3) * 4) return null
            return try {
                val decoded = Base64.getDecoder().decode(payload)
                if (decoded.isEmpty() || decoded.size > MAX_LOGO_BYTES) null else decoded
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * 获取当前 NocoBase 实例的 Logo URL（不下载图片内容，用于比对缓存）
     */
    suspend fun fetchLogoUrl(serverUrl: String, token: String?): String? = withContext(Dispatchers.IO) {
        val normalized = NocoBaseApiClient.normalizeServerUrl(serverUrl)
        val endpoints = listOf(
            "$normalized/api/systemSettings:get/1?appends[]=logo",
            "$normalized/api/systemSettings:get/1?appends=logo",
            "$normalized/api/systemSettings:get?appends[]=logo",
            "$normalized/api/systemSettings:get?appends=logo"
        )

        for (endpoint in endpoints) {
            try {
                val requestBuilder = Request.Builder()
                    .url(endpoint)
                    .header("X-Authenticator", "basic")
                    .get()
                if (!token.isNullOrBlank()) {
                    requestBuilder.header("Authorization", "Bearer $token")
                }

                NocoBaseApiClient.client.newCall(requestBuilder.build()).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.let {
                            readBoundedBytes(it.byteStream(), 3 * 1024 * 1024)?.toString(Charsets.UTF_8)
                        } ?: return@withContext null
                        val rawLogo = extractRawLogoUrl(body)
                        if (!rawLogo.isNullOrBlank()) {
                            return@withContext rawLogo
                        }
                        // Continue trying next endpoint format (e.g. appends[]=logo vs appends=logo)
                    } else if (response.code != 404) {
                        return@withContext null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@withContext null
            }
        }
        null
    }

    /**
     * 根据原始 logo 字段下载图片字节（跨域绝不发送 Authorization Token）
     */
    suspend fun downloadLogo(rawLogoUrl: String, serverUrl: String, token: String?): FetchedLogo? =
        withContext(Dispatchers.IO) {
            val candidates = resolveLogoCandidates(rawLogoUrl, serverUrl)
            for (candidate in candidates) {
                if (candidate.startsWith("data:image/", ignoreCase = true)) {
                    val bytes = decodeBase64DataUri(candidate) ?: continue
                    return@withContext FetchedLogo(sourceUrl = rawLogoUrl, bytes = bytes)
                }

                // 先以无凭据方式下载（支持公开 CDN / OSS 重定向，不泄露 Token）
                val publicResult = downloadWithClient(publicImageClient, candidate, authToken = null)
                if (publicResult.bytes != null) {
                    return@withContext FetchedLogo(sourceUrl = rawLogoUrl, bytes = publicResult.bytes)
                }

                // 仅当收到 401/403 且目标与当前实例严格同源时，使用禁用重定向的客户端携带 Token 重试
                if ((publicResult.statusCode == 401 || publicResult.statusCode == 403) &&
                    !token.isNullOrBlank() &&
                    WebUrlPolicy.sameOrigin(serverUrl, candidate)
                ) {
                    val authedResult = downloadWithClient(NocoBaseApiClient.client, candidate, authToken = token)
                    if (authedResult.bytes != null) {
                        return@withContext FetchedLogo(sourceUrl = rawLogoUrl, bytes = authedResult.bytes)
                    }
                    // 若认证接口返回 3xx 重定向（例如跳转至预签名 OSS/S3/CDN 或静态资源路径），
                    // 不携带 Authorization 令牌跟随重定向下载，确保令牌绝不泄露给重定向目标
                    val redirectUrl = resolveRedirectUrl(candidate, authedResult.redirectLocation)
                    if (authedResult.statusCode in 301..308 && redirectUrl != null) {
                        val redirectSameOrigin = WebUrlPolicy.sameOrigin(serverUrl, redirectUrl)
                        val redirectResult = downloadWithClient(publicImageClient, redirectUrl, authToken = null)
                        if (redirectResult.bytes != null) {
                            return@withContext FetchedLogo(sourceUrl = rawLogoUrl, bytes = redirectResult.bytes)
                        }
                        if ((redirectResult.statusCode == 401 || redirectResult.statusCode == 403) && redirectSameOrigin) {
                            val authedRedirectResult = downloadWithClient(NocoBaseApiClient.client, redirectUrl, authToken = token)
                            if (authedRedirectResult.bytes != null) {
                                return@withContext FetchedLogo(sourceUrl = rawLogoUrl, bytes = authedRedirectResult.bytes)
                            }
                        }
                    }
                }
            }
            null
        }

    private data class DownloadAttempt(
        val statusCode: Int,
        val bytes: ByteArray?,
        val redirectLocation: String? = null
    )

    internal fun resolveRedirectUrl(baseUrl: String, location: String?): String? {
        val trimmed = location?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val resolved = try {
            URI(baseUrl).resolve(trimmed).toString()
        } catch (_: Exception) {
            return null
        }
        return resolved.takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
    }

    private fun downloadWithClient(client: OkHttpClient, url: String, authToken: String?): DownloadAttempt {
        return try {
            val builder = Request.Builder().url(url).get()
            if (!authToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $authToken")
            }
            client.newCall(builder.build()).execute().use { response ->
                val code = response.code
                if (code in 301..308) {
                    return DownloadAttempt(code, null, response.header("Location"))
                }
                if (!response.isSuccessful) {
                    return DownloadAttempt(code, null)
                }
                val body = response.body ?: return DownloadAttempt(code, null)
                val contentLength = body.contentLength()
                if (contentLength > MAX_LOGO_BYTES) {
                    return DownloadAttempt(code, null)
                }
                val bytes = readBoundedBytes(body.byteStream(), MAX_LOGO_BYTES)
                    ?: return DownloadAttempt(code, null)
                DownloadAttempt(code, bytes)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DownloadAttempt(-1, null)
        }
    }

    private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Int): ByteArray? {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray().takeIf { it.isNotEmpty() }
    }
}
