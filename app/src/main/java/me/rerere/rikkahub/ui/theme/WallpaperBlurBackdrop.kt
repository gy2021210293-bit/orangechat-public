/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.rerere.rikkahub.ui.components.ui.chatDelicateGlassRim
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

internal const val WALLPAPER_BLUR_DOWNSAMPLE = 4

/**
 * 预模糊壁纸底图状态。
 */
@Stable
class WallpaperBlurBackdropState {
    var rootPosition: Offset? by mutableStateOf(null)
    var rootSize: IntSize by mutableStateOf(IntSize.Zero)
    var blurredBitmap: ImageBitmap? by mutableStateOf(null)
}

val LocalWallpaperBlurBackdrop = compositionLocalOf<WallpaperBlurBackdropState?> { null }

/**
 * 为滚动列表中的气泡/卡片提供零重组的静态预模糊壁纸裁切底纹 + 细描边和轻阴影。
 */
fun Modifier.wallpaperFrostedSurface(
    shape: Shape,
    tintColor: Color,
    borderBrush: Brush,
    shadowColor: Color,
    borderWidth: Dp = 0.75.dp,
    shadowElevation: Dp = 3.dp,
    transparency: Float = 0.30f,
    wallpaperOpacityMultiplier: Float = 1f,
    crystalSurfaceAlpha: Float? = null,
): Modifier = composed {
    val backdrop = LocalWallpaperBlurBackdrop.current
    val crystal = LocalChatCrystalGlass.current
    val colors = MaterialTheme.colorScheme
    val shadowTint = if (crystal && crystalSurfaceAlpha != null) {
        lerp(colors.onSurface, colors.primary, 0.22f)
    } else null
    val light = chatCrystalGlassLight(withSheen = crystalSurfaceAlpha != null, delicate = true)
    var surfacePosition by remember(backdrop) { mutableStateOf<Offset?>(null) }
    val glassTint = tintColor.copy(
        alpha = if (crystal && crystalSurfaceAlpha != null) crystalSurfaceAlpha
        else chatGlassTintAlpha(tintColor.alpha, transparency),
    )
    val wallpaperAlpha = (0.82f - 0.27f * transparency.coerceIn(0f, 1f)) *
        wallpaperOpacityMultiplier.coerceIn(0f, 1f)
    val effectiveElevation = if (backdrop?.blurredBitmap != null) shadowElevation else (shadowElevation * 0.55f)

    this
        .then(
            if (crystal) {
                Modifier.chatDelicateGlassRim(shape, shadowTint)
            } else if (effectiveElevation > 0.dp) {
                Modifier.shadow(
                    elevation = effectiveElevation,
                    shape = shape,
                    clip = false,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                )
            } else {
                Modifier
            }
        )
        .onGloballyPositioned { surfacePosition = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            val blurred = backdrop?.blurredBitmap
            // Observe both positions during drawing, regardless of layout callback order.
            val rootPosition = backdrop?.rootPosition
            val position = surfacePosition
            val topLeft = if (rootPosition != null && position != null) position - rootPosition else null
            val rootSize = backdrop?.rootSize ?: IntSize.Zero

            if (blurred != null &&
                topLeft != null &&
                rootSize.width > 0 && rootSize.height > 0 &&
                size.width > 0f && size.height > 0f
            ) {
                val visLeft = topLeft.x.coerceAtLeast(0f)
                val visTop = topLeft.y.coerceAtLeast(0f)
                val visRight = (topLeft.x + size.width).coerceAtMost(rootSize.width.toFloat())
                val visBottom = (topLeft.y + size.height).coerceAtMost(rootSize.height.toFloat())

                if (visRight > visLeft && visBottom > visTop) {
                    val scaleX = blurred.width.toFloat() / rootSize.width.toFloat()
                    val scaleY = blurred.height.toFloat() / rootSize.height.toFloat()

                    val srcLeft = (visLeft * scaleX).roundToInt().coerceIn(0, blurred.width - 1)
                    val srcTop = (visTop * scaleY).roundToInt().coerceIn(0, blurred.height - 1)
                    val srcRight = (visRight * scaleX).roundToInt().coerceIn(srcLeft + 1, blurred.width)
                    val srcBottom = (visBottom * scaleY).roundToInt().coerceIn(srcTop + 1, blurred.height)

                    val dstLeft = (visLeft - topLeft.x).roundToInt()
                    val dstTop = (visTop - topLeft.y).roundToInt()
                    val dstWidth = (visRight - visLeft).roundToInt().coerceAtLeast(1)
                    val dstHeight = (visBottom - visTop).roundToInt().coerceAtLeast(1)

                    drawImage(
                        image = blurred,
                        srcOffset = IntOffset(srcLeft, srcTop),
                        srcSize = IntSize(srcRight - srcLeft, srcBottom - srcTop),
                        dstOffset = IntOffset(dstLeft, dstTop),
                        dstSize = IntSize(dstWidth, dstHeight),
                        alpha = wallpaperAlpha,
                    )
                }
            }
            drawRect(color = glassTint)
        }
        .then(light)
        .then(if (crystal) Modifier else Modifier.border(width = borderWidth, brush = borderBrush, shape = shape))
}

/**
 * 仅在静态壁纸或屏幕尺寸变化时，在后台线程按 [ContentScale.Crop] 精准对齐并降采样 1/4 后执行 StackBlur。
 */
suspend fun buildPreBlurredWallpaper(
    context: Context,
    model: Any,
    rootSize: IntSize,
    backgroundColor: Color,
    backgroundOpacity: Float,
    blurRadiusPx: Float,
): ImageBitmap? = withContext(Dispatchers.Default) {
    if (rootSize.width <= 0 || rootSize.height <= 0) return@withContext null
    val targetW = (rootSize.width / WALLPAPER_BLUR_DOWNSAMPLE).coerceAtLeast(1)
    val targetH = (rootSize.height / WALLPAPER_BLUR_DOWNSAMPLE).coerceAtLeast(1)

    val result = try {
        context.imageLoader.execute(
            ImageRequest.Builder(context)
                .data(model)
                .size(targetW.coerceAtLeast(64), targetH.coerceAtLeast(64))
                .allowHardware(false)
                .build()
        )
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        return@withContext null
    } as? SuccessResult ?: return@withContext null

    val srcBitmap = result.image.toBitmap()
    if (srcBitmap.width <= 0 || srcBitmap.height <= 0) return@withContext null

    val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    canvas.drawColor(backgroundColor.toArgb())

    // 按实际屏幕尺寸的 ContentScale.Crop 等比缩放到 1/4 画布，确保气泡底纹与背后壁纸像素级对齐
    val cropScale = max(
        targetW.toFloat() / srcBitmap.width.toFloat(),
        targetH.toFloat() / srcBitmap.height.toFloat(),
    )
    val dx = (targetW - srcBitmap.width * cropScale) * 0.5f
    val dy = (targetH - srcBitmap.height * cropScale) * 0.5f
    val matrix = Matrix().apply {
        setScale(cropScale, cropScale)
        postTranslate(dx, dy)
    }
    val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        alpha = (backgroundOpacity.coerceIn(0f, 1f) * 255f).roundToInt()
    }
    canvas.drawBitmap(srcBitmap, matrix, imgPaint)

    stackBlurInPlace(output, (blurRadiusPx / WALLPAPER_BLUR_DOWNSAMPLE).roundToInt())
    output.asImageBitmap()
}

/**
 * 纯 Kotlin 整型 StackBlur：在 1/4 分辨率位图上单次耗时仅数毫秒，无需跨版本硬件回读。
 */
internal fun stackBlurInPlace(bitmap: Bitmap, radius: Int) {
    if (radius < 1) return
    val w = bitmap.width
    val h = bitmap.height
    if (w < 2 || h < 2) return

    val pix = IntArray(w * h)
    bitmap.getPixels(pix, 0, w, 0, 0, w, h)

    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = radius + radius + 1

    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    var rsum: Int
    var gsum: Int
    var bsum: Int
    var x: Int
    var y: Int
    var i: Int
    var p: Int
    var yp: Int
    var yi: Int
    var yw: Int
    val vmin = IntArray(max(w, h))

    var divsum = (div + 1) shr 1
    divsum *= divsum
    val dv = IntArray(256 * divsum)
    for (idx in dv.indices) {
        dv[idx] = idx / divsum
    }

    yw = 0
    yi = 0

    val stack = Array(div) { IntArray(3) }
    var stackpointer: Int
    var stackstart: Int
    var sir: IntArray
    var rbs: Int
    val r1 = radius + 1
    var routsum: Int
    var goutsum: Int
    var boutsum: Int
    var rinsum: Int
    var ginsum: Int
    var binsum: Int

    y = 0
    while (y < h) {
        bsum = 0
        gsum = 0
        rsum = 0
        boutsum = 0
        goutsum = 0
        routsum = 0
        binsum = 0
        ginsum = 0
        rinsum = 0
        i = -radius
        while (i <= radius) {
            p = pix[yi + i.coerceIn(0, wm)]
            sir = stack[i + radius]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rbs = r1 - abs(i)
            rsum += sir[0] * rbs
            gsum += sir[1] * rbs
            bsum += sir[2] * rbs
            if (i > 0) {
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
            } else {
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
            }
            i++
        }
        stackpointer = radius

        x = 0
        while (x < w) {
            r[yi] = dv[rsum]
            g[yi] = dv[gsum]
            b[yi] = dv[bsum]

            rsum -= routsum
            gsum -= goutsum
            bsum -= boutsum

            stackstart = stackpointer - radius + div
            sir = stack[stackstart % div]

            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]

            if (y == 0) {
                vmin[x] = (x + radius + 1).coerceAtMost(wm)
            }
            p = pix[yw + vmin[x]]

            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff

            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]

            rsum += rinsum
            gsum += ginsum
            bsum += binsum

            stackpointer = (stackpointer + 1) % div
            sir = stack[stackpointer % div]

            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]

            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]

            yi++
            x++
        }
        yw += w
        y++
    }

    x = 0
    while (x < w) {
        bsum = 0
        gsum = 0
        rsum = 0
        boutsum = 0
        goutsum = 0
        routsum = 0
        binsum = 0
        ginsum = 0
        rinsum = 0
        yp = -radius * w
        i = -radius
        while (i <= radius) {
            yi = max(0, yp) + x
            sir = stack[i + radius]
            sir[0] = r[yi]
            sir[1] = g[yi]
            sir[2] = b[yi]
            rbs = r1 - abs(i)
            rsum += r[yi] * rbs
            gsum += g[yi] * rbs
            bsum += b[yi] * rbs
            if (i > 0) {
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
            } else {
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
            }
            if (i < hm) {
                yp += w
            }
            i++
        }
        yi = x
        stackpointer = radius
        y = 0
        while (y < h) {
            pix[yi] = (0xff000000.toInt()) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

            rsum -= routsum
            gsum -= goutsum
            bsum -= boutsum

            stackstart = stackpointer - radius + div
            sir = stack[stackstart % div]

            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]

            if (x == 0) {
                vmin[y] = (y + r1).coerceAtMost(hm) * w
            }
            p = x + vmin[y]

            sir[0] = r[p]
            sir[1] = g[p]
            sir[2] = b[p]

            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]

            rsum += rinsum
            gsum += ginsum
            bsum += binsum

            stackpointer = (stackpointer + 1) % div
            sir = stack[stackpointer]

            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]

            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]

            yi += w
            y++
        }
        x++
    }

    bitmap.setPixels(pix, 0, w, 0, 0, w, h)
}
