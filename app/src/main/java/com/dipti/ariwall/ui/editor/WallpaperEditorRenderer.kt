package com.dipti.ariwall.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Resolution-independent AGSL shaders (API 33+) and OOM-safe Canvas/Bitmap renderer
 * for exporting Studio Wallpaper Editor edits onto the full-resolution `=s0` image.
 */
object WallpaperEditorRenderer {

    private const val MAX_EXPORT_DIMENSION_PX = 3840

    const val WAVES_AGSL = """
        uniform shader contents;
        uniform float2 resolution;
        uniform float intensity;
        half4 main(float2 fragCoord) {
            float amp = intensity * min(resolution.x, resolution.y) * 0.025;
            float freq = 18.0 / max(resolution.y, 1.0);
            float2 uv = fragCoord;
            uv.x += sin(fragCoord.y * freq) * amp;
            uv.y += cos(fragCoord.x * freq * 0.75) * amp * 0.35;
            uv = clamp(uv, float2(0.0), resolution - float2(1.0));
            return contents.eval(uv);
        }
    """

    const val PIXELATE_AGSL = """
        uniform shader contents;
        uniform float2 resolution;
        uniform float intensity;
        half4 main(float2 fragCoord) {
            float baseSize = max(resolution.x, resolution.y);
            float cell = max(2.0, mix(2.0, baseSize / 36.0, intensity));
            float2 snapped = (floor(fragCoord / cell) + 0.5) * cell;
            snapped = clamp(snapped, float2(0.0), resolution - float2(1.0));
            return contents.eval(snapped);
        }
    """

    const val HEXAGONS_AGSL = """
        uniform shader contents;
        uniform float2 resolution;
        uniform float intensity;
        half4 main(float2 fragCoord) {
            float scale = mix(10.0, 56.0, intensity);
            float2 s = float2(1.0, 1.7320508);
            float2 p = fragCoord / scale;
            float4 hC = floor(float4(p, p - float2(0.5, 1.0)) / float4(s, s)) + 0.5;
            float4 h = float4(p - hC.xy * s, p - (hC.zw + 0.5) * s);
            float2 center = dot(h.xy, h.xy) < dot(h.zw, h.zw) ? hC.xy * s : (hC.zw + 0.5) * s;
            float2 samplePos = clamp(center * scale, float2(0.0), resolution - float2(1.0));
            half4 col = contents.eval(samplePos);
            float dist = min(length(h.xy), length(h.zw));
            float edge = smoothstep(0.45, 0.50, dist);
            return mix(col, col * 0.78, edge * 0.55);
        }
    """

    const val GRID_AGSL = """
        uniform shader contents;
        uniform float2 resolution;
        uniform float intensity;
        half4 main(float2 fragCoord) {
            half4 col = contents.eval(fragCoord);
            float cell = mix(16.0, 64.0, intensity);
            float2 g = mod(fragCoord, cell);
            float lineWidth = mix(1.0, 2.5, intensity);
            float isLine = (g.x < lineWidth || g.y < lineWidth) ? 1.0 : 0.0;
            half3 gridCol = mix(col.rgb, half3(1.0), 0.14 + 0.18 * intensity);
            return half4(mix(col.rgb, gridCol, isLine), col.a);
        }
    """

    const val DOT_GRID_AGSL = """
        uniform shader contents;
        uniform float2 resolution;
        uniform float intensity;
        half4 main(float2 fragCoord) {
            half4 col = contents.eval(fragCoord);
            float cell = mix(16.0, 56.0, intensity);
            float2 g = mod(fragCoord, cell) - cell * 0.5;
            float radius = cell * mix(0.09, 0.22, intensity);
            float dot = 1.0 - smoothstep(radius * 0.7, radius, length(g));
            half3 dotCol = mix(col.rgb, half3(0.0), 0.35 + 0.25 * intensity);
            return half4(mix(col.rgb, dotCol, dot * 0.65), col.a);
        }
    """

    fun buildAgslShader(effect: OpticalEffect): String? = when (effect) {
        OpticalEffect.WAVES -> WAVES_AGSL
        OpticalEffect.PIXELATE -> PIXELATE_AGSL
        OpticalEffect.HEXAGONS -> HEXAGONS_AGSL
        OpticalEffect.GRID -> GRID_AGSL
        OpticalEffect.DOT_GRID -> DOT_GRID_AGSL
        OpticalEffect.NONE, OpticalEffect.ATMOSPHERE -> null
    }

    suspend fun renderToFile(
        sourceFile: File,
        outputFile: File,
        params: WallpaperEditParams,
        outputMimeType: String = "image/jpeg",
    ): Result<File> = withContext(Dispatchers.Default) {
        runCatching {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                throw IOException("Original wallpaper file is unavailable.")
            }

            outputFile.parentFile?.mkdirs()

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw IOException("Could not read wallpaper dimensions.")
            }

            val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_EXPORT_DIMENSION_PX)
            val srcBitmap = decodeSafely(sourceFile, sampleSize)
            try {
                // Apply crop/zoom framing if user zoomed in
                val croppedBitmap = applyZoomCrop(srcBitmap, params.zoom, params.panX, params.panY)
                val workingBitmap = if (croppedBitmap !== srcBitmap) {
                    srcBitmap.recycle()
                    croppedBitmap
                } else {
                    srcBitmap
                }

                // Allocate output bitmap
                val outBitmap = Bitmap.createBitmap(
                    workingBitmap.width,
                    workingBitmap.height,
                    Bitmap.Config.ARGB_8888,
                )

                try {
                    val canvas = Canvas(outBitmap)
                    val colorPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = ColorMatrixColorFilter(params.toAndroidColorMatrix())
                    }

                    // Step 1: Apply color grading onto output
                    canvas.drawBitmap(workingBitmap, 0f, 0f, colorPaint)

                    // Step 2: Apply optical effect if selected
                    if (params.effect != OpticalEffect.NONE && params.effectIntensity > 0.01f) {
                        val gradedCopy = outBitmap.copy(Bitmap.Config.ARGB_8888, false)
                        try {
                            applyOpticalEffect(canvas, gradedCopy, params.effect, params.effectIntensity)
                        } finally {
                            gradedCopy.recycle()
                        }
                    }

                    // Compress to output file
                    val format = when (outputMimeType.lowercase()) {
                        "image/png" -> Bitmap.CompressFormat.PNG
                        "image/webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        else -> Bitmap.CompressFormat.JPEG
                    }
                    FileOutputStream(outputFile).use { fos ->
                        outBitmap.compress(format, 95, fos)
                        fos.flush()
                    }
                } finally {
                    outBitmap.recycle()
                    if (!workingBitmap.isRecycled) {
                        workingBitmap.recycle()
                    }
                }
            } catch (t: Throwable) {
                if (!srcBitmap.isRecycled) srcBitmap.recycle()
                throw t
            }

            outputFile
        }
    }

    private fun applyZoomCrop(
        src: Bitmap,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): Bitmap {
        val safeZoom = zoom.coerceIn(1f, 4f)
        if (safeZoom <= 1.01f) return src

        val cropW = (src.width / safeZoom).roundToInt().coerceIn(64, src.width)
        val cropH = (src.height / safeZoom).roundToInt().coerceIn(64, src.height)
        val maxOffsetX = (src.width - cropW) / 2f
        val maxOffsetY = (src.height - cropH) / 2f
        val left = ((src.width - cropW) / 2f - panX * maxOffsetX).roundToInt().coerceIn(0, src.width - cropW)
        val top = ((src.height - cropH) / 2f - panY * maxOffsetY).roundToInt().coerceIn(0, src.height - cropH)

        val result = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val srcRect = Rect(left, top, left + cropW, top + cropH)
        val dstRect = RectF(0f, 0f, src.width.toFloat(), src.height.toFloat())
        canvas.drawBitmap(src, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return result
    }

    private fun applyOpticalEffect(
        canvas: Canvas,
        source: Bitmap,
        effect: OpticalEffect,
        intensity: Float,
    ) {
        val w = source.width
        val h = source.height
        val t = intensity.coerceIn(0f, 1f)

        when (effect) {
            OpticalEffect.NONE -> Unit
            OpticalEffect.ATMOSPHERE -> {
                // Fast multi-pass downscale/upscale soft blur (works cleanly on every Android version)
                val factor = (1f + t * 22f).roundToInt().coerceIn(2, 24)
                val sw = (w / factor).coerceAtLeast(8)
                val sh = (h / factor).coerceAtLeast(8)
                val small = Bitmap.createScaledBitmap(source, sw, sh, true)
                val blurred = Bitmap.createScaledBitmap(small, w, h, true)
                small.recycle()
                canvas.drawBitmap(blurred, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                blurred.recycle()
            }
            OpticalEffect.PIXELATE -> {
                val cell = max(4, (max(w, h) * (0.004f + 0.028f * t)).roundToInt())
                val sw = (w / cell).coerceAtLeast(8)
                val sh = (h / cell).coerceAtLeast(8)
                val tiny = Bitmap.createScaledBitmap(source, sw, sh, true)
                val pixelated = Bitmap.createScaledBitmap(tiny, w, h, false)
                tiny.recycle()
                val paint = Paint().apply { isFilterBitmap = false }
                canvas.drawBitmap(pixelated, 0f, 0f, paint)
                pixelated.recycle()
            }
            OpticalEffect.WAVES -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val shader = RuntimeShader(WAVES_AGSL).apply {
                        setInputShader(
                            "contents",
                            android.graphics.BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP),
                        )
                        setFloatUniform("resolution", w.toFloat(), h.toFloat())
                        setFloatUniform("intensity", t)
                    }
                    val paint = Paint().apply { this.shader = shader }
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                } else {
                    // Lightweight strip-based sinusoidal wave fallback (API 29-32)
                    val amp = t * minOf(w, h) * 0.022f
                    val stripH = max(4, h / 160)
                    val freq = 18f / max(h, 1)
                    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                    canvas.drawColor(Color.BLACK)
                    var y = 0
                    while (y < h) {
                        val bottom = (y + stripH).coerceAtMost(h)
                        val dx = sin(y * freq) * amp
                        canvas.drawBitmap(
                            source,
                            Rect(0, y, w, bottom),
                            RectF(dx, y.toFloat(), w + dx, bottom.toFloat()),
                            paint,
                        )
                        y = bottom
                    }
                }
            }
            OpticalEffect.HEXAGONS -> {
                val radius = (minOf(w, h) * (0.018f + 0.045f * t)).coerceAtLeast(10f)
                val hexW = sqrt(3f) * radius
                val hexH = 2f * radius
                val rowStep = hexH * 0.75f
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(1f, radius * 0.06f)
                    color = Color.argb(60, 0, 0, 0)
                }
                val path = Path()
                var row = 0
                var cy = 0f
                while (cy < h + radius) {
                    val xOffset = if (row % 2 == 1) hexW / 2f else 0f
                    var cx = xOffset
                    while (cx < w + radius) {
                        val px = cx.roundToInt().coerceIn(0, w - 1)
                        val py = cy.roundToInt().coerceIn(0, h - 1)
                        fillPaint.color = source.getPixel(px, py)
                        path.reset()
                        for (i in 0..5) {
                            val angle = Math.toRadians((60.0 * i) - 30.0)
                            val vx = cx + radius * cos(angle).toFloat()
                            val vy = cy + radius * sin(angle).toFloat()
                            if (i == 0) path.moveTo(vx, vy) else path.lineTo(vx, vy)
                        }
                        path.close()
                        canvas.drawPath(path, fillPaint)
                        canvas.drawPath(path, strokePaint)
                        cx += hexW
                    }
                    cy += rowStep
                    row++
                }
            }
            OpticalEffect.GRID -> {
                val cell = (minOf(w, h) * (0.025f + 0.055f * t)).coerceAtLeast(16f)
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((38 + 62 * t).roundToInt().coerceIn(0, 255), 255, 255, 255)
                    strokeWidth = (1f + 2f * t) * (minOf(w, h) / 1080f).coerceAtLeast(1f)
                }
                var x = cell
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h.toFloat(), linePaint)
                    x += cell
                }
                var y = cell
                while (y < h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, linePaint)
                    y += cell
                }
            }
            OpticalEffect.DOT_GRID -> {
                val cell = (minOf(w, h) * (0.025f + 0.055f * t)).coerceAtLeast(16f)
                val dotRadius = cell * (0.10f + 0.14f * t)
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((90 + 95 * t).roundToInt().coerceIn(0, 255), 0, 0, 0)
                    style = Paint.Style.FILL
                }
                var y = cell / 2f
                while (y < h) {
                    var x = cell / 2f
                    while (x < w) {
                        canvas.drawCircle(x, y, dotRadius, dotPaint)
                        x += cell
                    }
                    y += cell
                }
            }
        }
    }

    private fun decodeSafely(file: File, initialSampleSize: Int): Bitmap {
        var sampleSize = initialSampleSize.coerceAtLeast(1)
        repeat(3) {
            try {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                return BitmapFactory.decodeFile(file.absolutePath, options)
                    ?: throw IOException("Unable to decode wallpaper image.")
            } catch (_: OutOfMemoryError) {
                sampleSize *= 2
            }
        }
        throw IOException("Image is too large to decode safely into editor memory.")
    }

    private fun computeSampleSize(srcWidth: Int, srcHeight: Int, maxDim: Int): Int {
        var sampleSize = 1
        while (srcWidth / sampleSize > maxDim || srcHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }
        return sampleSize
    }
}
