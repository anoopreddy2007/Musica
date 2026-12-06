package com.musica.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class DynamicAlbumColors(
    val seed: Color,
    val gradientTop: Color,
    val gradientMid: Color,
    val gradientBottom: Color,
    val surfaceContainer: Color,
    val surfaceElevated: Color,
    val accent: Color,
    val onAccent: Color
) {
    companion object {
        val Default = DynamicAlbumColors(
            seed = Color(0xFF1DB954),
            gradientTop = Color(0xFF1A222B),
            gradientMid = Color(0xFF101318),
            gradientBottom = Color(0xFF09090B),
            surfaceContainer = Color(0xFF1B1F27),
            surfaceElevated = Color(0xFF282E3A),
            accent = Color.White,
            onAccent = Color.Black
        )

        fun fromSeed(seed: Color): DynamicAlbumColors {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(seed.toArgb(), hsl)
            val hue = hsl[0]
            val rawSat = hsl[1]

            val isMonochrome = rawSat < 0.11f
            val baseSat = if (isMonochrome) 0.08f else rawSat.coerceIn(0.45f, 0.80f)

            val topArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, baseSat, if (isMonochrome) 0.24f else 0.28f)
            )
            val midArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, (baseSat * 0.82f), 0.14f)
            )
            val bottomArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, (baseSat * 0.50f), 0.055f)
            )
            val surfaceArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, (baseSat * 0.65f), 0.16f)
            )
            val elevatedArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, (baseSat * 0.72f), 0.24f)
            )
            val accentArgb = if (isMonochrome) {
                Color.White.toArgb()
            } else {
                ColorUtils.HSLToColor(
                    floatArrayOf(hue, rawSat.coerceIn(0.55f, 0.88f), 0.72f)
                )
            }

            val accentColor = Color(accentArgb)
            val onAccentColor = if (ColorUtils.calculateLuminance(accentArgb) > 0.42) {
                Color.Black
            } else {
                Color.White
            }

            return DynamicAlbumColors(
                seed = seed,
                gradientTop = Color(topArgb),
                gradientMid = Color(midArgb),
                gradientBottom = Color(bottomArgb),
                surfaceContainer = Color(surfaceArgb),
                surfaceElevated = Color(elevatedArgb),
                accent = accentColor,
                onAccent = onAccentColor
            )
        }
    }
}

object AlbumColorExtractor {

    private val cache = LinkedHashMap<String, Color>(64, 0.75f, true)

    suspend fun extractSeedColor(context: Context, imageUrl: String?): Color? {
        if (imageUrl.isNullOrBlank()) return null

        synchronized(cache) {
            cache[imageUrl]?.let { return it }
        }

        return withContext(Dispatchers.IO) {
            try {
                val loader = context.imageLoader
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(120)
                    .allowHardware(false)
                    .build()

                val result = loader.execute(request)
                val drawable = (result as? SuccessResult)?.drawable ?: return@withContext null
                val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: return@withContext null

                val dominant = computeDominantColor(bitmap)
                synchronized(cache) {
                    cache[imageUrl] = dominant
                }
                dominant
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun computeDominantColor(bitmap: Bitmap): Color {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return DynamicAlbumColors.Default.seed

        // Crop out top/bottom 16% black letterbox bars common in YouTube hqdefault thumbnails
        val startY = (height * 0.16f).toInt()
        val endY = (height * 0.84f).toInt().coerceAtLeast(startY + 1)
        val startX = (width * 0.08f).toInt()
        val endX = (width * 0.92f).toInt().coerceAtLeast(startX + 1)

        val stepX = ((endX - startX) / 24).coerceAtLeast(1)
        val stepY = ((endY - startY) / 24).coerceAtLeast(1)

        val hueScores = FloatArray(24)
        val hueRedSum = FloatArray(24)
        val hueGreenSum = FloatArray(24)
        val hueBlueSum = FloatArray(24)
        val hueWeightSum = FloatArray(24)

        var monoScore = 0f
        var monoR = 0f
        var monoG = 0f
        var monoB = 0f
        var monoWeight = 0f

        val hsl = FloatArray(3)

        for (y in startY until endY step stepY) {
            for (x in startX until endX step stepX) {
                val pixel = bitmap.getPixel(x, y)
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha < 180) continue

                ColorUtils.colorToHSL(pixel, hsl)
                val hue = hsl[0]
                val sat = hsl[1]
                val light = hsl[2]

                if (light < 0.05f || light > 0.94f) continue

                val r = ((pixel ushr 16) and 0xFF).toFloat()
                val g = ((pixel ushr 8) and 0xFF).toFloat()
                val b = (pixel and 0xFF).toFloat()

                if (sat < 0.12f) {
                    val weight = 0.25f * (1f - abs(light - 0.45f))
                    monoScore += weight
                    monoR += r * weight
                    monoG += g * weight
                    monoB += b * weight
                    monoWeight += weight
                } else {
                    val bucket = ((hue / 15f).toInt()).coerceIn(0, 23)
                    val midLightBonus = 1f - abs(light - 0.48f)
                    val weight = (sat * sat * 3.4f + 0.45f) * (0.45f + midLightBonus)
                    hueScores[bucket] += weight
                    hueRedSum[bucket] += r * weight
                    hueGreenSum[bucket] += g * weight
                    hueBlueSum[bucket] += b * weight
                    hueWeightSum[bucket] += weight
                }
            }
        }

        var bestBucket = -1
        var bestScore = 0f
        for (i in 0 until 24) {
            if (hueScores[i] > bestScore) {
                bestScore = hueScores[i]
                bestBucket = i
            }
        }

        return if (bestBucket >= 0 && bestScore > monoScore * 0.28f && hueWeightSum[bestBucket] > 0f) {
            val w = hueWeightSum[bestBucket]
            Color(
                red = (hueRedSum[bestBucket] / w / 255f).coerceIn(0f, 1f),
                green = (hueGreenSum[bestBucket] / w / 255f).coerceIn(0f, 1f),
                blue = (hueBlueSum[bestBucket] / w / 255f).coerceIn(0f, 1f)
            )
        } else if (monoWeight > 0f) {
            Color(
                red = (monoR / monoWeight / 255f).coerceIn(0f, 1f),
                green = (monoG / monoWeight / 255f).coerceIn(0f, 1f),
                blue = (monoB / monoWeight / 255f).coerceIn(0f, 1f)
            )
        } else {
            DynamicAlbumColors.Default.seed
        }
    }
}

@Composable
fun rememberDynamicAlbumColors(imageUrl: String?): DynamicAlbumColors {
    val context = LocalContext.current
    var targetPalette by remember { mutableStateOf(DynamicAlbumColors.Default) }

    LaunchedEffect(imageUrl) {
        if (imageUrl.isNullOrBlank()) {
            targetPalette = DynamicAlbumColors.Default
        } else {
            val extracted = AlbumColorExtractor.extractSeedColor(context, imageUrl)
            targetPalette = if (extracted != null) {
                DynamicAlbumColors.fromSeed(extracted)
            } else {
                DynamicAlbumColors.Default
            }
        }
    }

    return targetPalette
}