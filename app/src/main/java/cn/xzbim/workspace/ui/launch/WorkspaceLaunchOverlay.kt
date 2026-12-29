package cn.xzbim.workspace.ui.launch

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import cn.xzbim.workspace.R
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 工作空间连接过渡页 Logo 尺寸与布局约定：
 * 先按屏幕密度计算自然 dp 尺寸，再等比约束到 [MinWidth]..[MaxWidth] 与 [MaxHeight] 范围内
 * （宽度过小的 Logo 会等比拉宽，过大的 Logo 等比缩小，始终保持原图宽高比不拉伸变形）。
 */
object WorkspaceLaunchLogoSpec {
    /** 固定占位高度，确保默认图标切换为实例 Logo 时下方文字与进度条不跳动 */
    val SlotHeight = 76.dp
    val DefaultIconSize = 64.dp
    val MinWidth = 140.dp
    val MaxWidth = 220.dp
    val MaxHeight = 64.dp

    internal fun computeDisplaySizeDp(
        pixelWidth: Int,
        pixelHeight: Int,
        density: Float
    ): Pair<Float, Float> {
        if (pixelWidth <= 0 || pixelHeight <= 0 || density <= 0f) {
            return DefaultIconSize.value to DefaultIconSize.value
        }
        var w = pixelWidth / density
        var h = pixelHeight / density

        val minW = MinWidth.value
        val maxW = MaxWidth.value
        val maxH = MaxHeight.value

        if (w < minW) {
            val upScale = minW / w
            w *= upScale
            h *= upScale
        }
        if (w > maxW || h > maxH) {
            val downScale = minOf(maxW / w, maxH / h)
            w *= downScale
            h *= downScale
        }
        return w to h
    }
}

internal enum class LogoBackdropStyle {
    NONE,
    DARK,
    LIGHT
}

internal object LogoContrastAnalyzer {
    private const val MAX_SAMPLE_GRID = 48
    private const val ALPHA_THRESHOLD = 0.25f
    private const val MIN_CONTRAST_RATIO = 2.2f

    /**
     * 基于采样像素的透明度与亮度，判断 Logo 是否与当前背景接近融色。
     * 仅在透明底 PNG 与背景对比度过低时返回阴影风格，避免破坏正常彩色 Logo。
     */
    fun chooseBackdrop(
        hasTransparency: Boolean,
        avgForegroundLuminance: Float,
        backgroundLuminance: Float
    ): LogoBackdropStyle {
        if (!hasTransparency) return LogoBackdropStyle.NONE
        val high = maxOf(avgForegroundLuminance, backgroundLuminance) + 0.05f
        val low = minOf(avgForegroundLuminance, backgroundLuminance) + 0.05f
        val contrastRatio = high / low
        if (contrastRatio >= MIN_CONTRAST_RATIO) return LogoBackdropStyle.NONE
        return if (avgForegroundLuminance >= 0.5f) {
            LogoBackdropStyle.DARK
        } else {
            LogoBackdropStyle.LIGHT
        }
    }

    fun analyze(bitmap: ImageBitmap, backgroundColor: Color): LogoBackdropStyle {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return LogoBackdropStyle.NONE

        val pixels = try {
            bitmap.toPixelMap()
        } catch (_: Exception) {
            return LogoBackdropStyle.NONE
        }

        val stepX = (width / MAX_SAMPLE_GRID).coerceAtLeast(1)
        val stepY = (height / MAX_SAMPLE_GRID).coerceAtLeast(1)
        var transparentCount = 0
        var visibleCount = 0
        var luminanceSum = 0.0

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val color = pixels[x, y]
                if (color.alpha < ALPHA_THRESHOLD) {
                    transparentCount++
                } else {
                    visibleCount++
                    luminanceSum += color.luminance().toDouble()
                }
                x += stepX
            }
            y += stepY
        }

        if (visibleCount == 0) return LogoBackdropStyle.NONE
        val avgLum = (luminanceSum / visibleCount).toFloat()
        return chooseBackdrop(
            hasTransparency = transparentCount > 0,
            avgForegroundLuminance = avgLum,
            backgroundLuminance = backgroundColor.luminance()
        )
    }

    /**
     * 先裁掉透明 PNG 四周多余的空白透明边，再按 Alpha 轮廓生成柔和贴边阴影/微光（无矩形底色块），
     * 避免因原图画布留白过多导致视觉 Logo 显小，同时让浅底白标与深底黑标自然清晰可见。
     */
    fun applyContourShadow(source: ImageBitmap, style: LogoBackdropStyle): ImageBitmap {
        return try {
            val raw = source.asAndroidBitmap()
            val argb = if (raw.config == Bitmap.Config.ARGB_8888) {
                raw
            } else {
                raw.copy(Bitmap.Config.ARGB_8888, false)
            }
            val cropped = trimTransparentBounds(argb)
            if (argb !== raw && cropped !== argb) {
                argb.recycle()
            }

            if (style == LogoBackdropStyle.NONE) {
                return if (cropped === raw) source else cropped.asImageBitmap()
            }

            val w = cropped.width
            val h = cropped.height
            if (w <= 0 || h <= 0) return source

            val baseUnit = maxOf(w, h).toFloat()
            val softRadius = (baseUnit * 0.028f).coerceIn(3f, 20f)
            val edgeRadius = (baseUnit * 0.009f).coerceIn(1.2f, 5f)
            val offsetY = (baseUnit * 0.009f).coerceIn(1f, 5f)
            val pad = ceil(softRadius + offsetY + 2f).roundToInt()

            val alphaMask = cropped.extractAlpha()
            val out = createBitmap(w + pad * 2, h + pad * 2)
            val canvas = Canvas(out)

            val isDarkShadow = style == LogoBackdropStyle.DARK
            val softColor = if (isDarkShadow) 0x7A0F172A.toInt() else 0x6EF8FAFC.toInt()
            val edgeColor = if (isDarkShadow) 0x550F172A.toInt() else 0x4DF8FAFC.toInt()

            // 第一层：贴合轮廓的柔和外阴影/微光（带轻微下偏移，增强立体感）
            val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = softColor
                maskFilter = BlurMaskFilter(softRadius, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawBitmap(alphaMask, pad.toFloat(), pad.toFloat() + offsetY, softPaint)

            // 第二层：极细贴边轮廓光晕，确保细笔画/文字不融入背景
            val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = edgeColor
                maskFilter = BlurMaskFilter(edgeRadius, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawBitmap(alphaMask, pad.toFloat(), pad.toFloat(), edgePaint)

            // 顶层：绘制原始清晰 Logo
            canvas.drawBitmap(cropped, pad.toFloat(), pad.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG))

            alphaMask.recycle()
            if (cropped !== raw) {
                cropped.recycle()
            }
            out.asImageBitmap()
        } catch (_: Exception) {
            source
        }
    }

    private fun trimTransparentBounds(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return bitmap

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        val alphaThreshold = 16

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha >= alphaThreshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX < minX || maxY < minY) return bitmap
        val trimW = maxX - minX + 1
        val trimH = maxY - minY + 1
        // 四周几乎没有多余透明边时直接返回原图
        if (trimW >= w - 2 && trimH >= h - 2) return bitmap
        return Bitmap.createBitmap(bitmap, minX, minY, trimW, trimH)
    }
}

/**
 * 工作空间冷启动/加载无感过渡页 Overlay（展示实例 Logo 或默认 App 图标、空间名称、服务器地址与 M3 加载动画）
 */
@Composable
fun WorkspaceLaunchOverlay(
    visible: Boolean,
    workspaceName: String,
    modifier: Modifier = Modifier,
    serverUrl: String = "",
    logoBitmap: ImageBitmap? = null
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val renderedLogo = remember(logoBitmap, backgroundColor) {
        if (logoBitmap != null) {
            val style = LogoContrastAnalyzer.analyze(logoBitmap, backgroundColor)
            LogoContrastAnalyzer.applyContourShadow(logoBitmap, style)
        } else {
            null
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(animationSpec = tween(300)),
        modifier = modifier.fillMaxSize()
    ) {
        Surface(
            color = backgroundColor,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // 固定高度 Logo 占位区：按目标宽度等比缩放，高度不超过上限
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WorkspaceLaunchLogoSpec.SlotHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(
                        targetState = renderedLogo,
                        animationSpec = tween(220),
                        label = "launch_logo_crossfade"
                    ) { bitmap ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(WorkspaceLaunchLogoSpec.SlotHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bitmap != null) {
                                val density = LocalDensity.current.density
                                val (targetW, targetH) = remember(bitmap, density) {
                                    WorkspaceLaunchLogoSpec.computeDisplaySizeDp(bitmap.width, bitmap.height, density)
                                }
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = "Workspace Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(width = targetW.dp, height = targetH.dp)
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                    contentDescription = "App Logo",
                                    modifier = Modifier.size(WorkspaceLaunchLogoSpec.DefaultIconSize)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 工作空间名称（直接跟在 Logo 位置下方）
                Text(
                    text = workspaceName.ifBlank { "工作空间" },
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                // 空间服务器地址（小字跟在空间名称下方）
                if (serverUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = serverUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 连接状态说明
                Text(
                    text = stringResource(id = R.string.connecting_workspace),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(40.dp))

                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.5.dp
                )
            }
        }
    }
}
