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
            val rawLight = hsl[2]

            val isWhiteOrSilver = rawSat < 0.20f && rawLight >= 0.64f
            val isMonochrome = rawSat < 0.16f

            if (isWhiteOrSilver) {
                return DynamicAlbumColors(
                    seed = seed,
                    gradientTop = Color(0xFF6B7079),
                    gradientMid = Color(0xFF2B2E34),
                    gradientBottom = Color(0xFF101114),
                    surfaceContainer = Color(0xFF33373E),
                    surfaceElevated = Color(0xFF454A53),
                    accent = Color.White,
                    onAccent = Color.Black
                )
            }

            val baseSat = if (isMonochrome) 0.06f else rawSat.coerceIn(0.45f, 0.85f)

            val topArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, baseSat, if (isMonochrome) 0.26f else 0.30f)
            )
            val midArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, (baseSat * 0.84f), 0.15f)
            )
            val bottomArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, (baseSat * 0.52f), 0.06f)
            )
            val surfaceArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, (baseSat * 0.66f), 0.17f)
            )
            val elevatedArgb = ColorUtils.HSLToColor(
                floatArrayOf(hue, (baseSat * 0.74f), 0.25f)
            )
            val accentArgb = if (isMonochrome) {
                Color.White.toArgb()
            } else {
                ColorUtils.HSLToColor(
                    floatArrayOf(hue, rawSat.coerceIn(0.58f, 0.90f), 0.72f)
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

    suspend fun extractSeedColor(
        context: Context,
        imageUrl: String?,
        fallbackUrl: String? = null
    ): Color? {
        val primary = imageUrl?.takeIf { it.isNotBlank() } ?: return null
        val cacheKey = "${primary}|${fallbackUrl.orEmpty()}"

        synchronized(cache) {
            cache[cacheKey]?.let { return it }
        }

        return withContext(Dispatchers.IO) {
            val bitmap = loadBitmap(context, primary)
                ?: fallbackUrl?.takeIf { it.isNotBlank() && it != primary }?.let { loadBitmap(context, it) }
                ?: return@withContext null

            val dominant = computeDominantColor(bitmap)
            synchronized(cache) {
                cache[cacheKey] = dominant
            }
            dominant
        }
    }

    private suspend fun loadBitmap(context: Context, url: String): Bitmap? {
        return try {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(160)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request)
            val drawable = (result as? SuccessResult)?.drawable ?: return null
            (drawable as? BitmapDrawable)?.bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun computeDominantColor(bitmap: Bitmap): Color {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return DynamicAlbumColors.Default.seed

        // For 16:9 widescreen YouTube thumbnails, crop to the center square cover
        // so side pillars / watermarks / letterbox bars are excluded.
        val isWidescreen = width > height * 1.25f
        val startX = if (isWidescreen) (width * 0.22f).toInt() else (width * 0.08f).toInt()
        val endX = (if (isWidescreen) (width * 0.78f).toInt() else (width * 0.92f).toInt())
            .coerceAtLeast(startX + 1)
        val startY = if (isWidescreen) (height * 0.08f).toInt() else (height * 0.14f).toInt()
        val endY = (if (isWidescreen) (height * 0.92f).toInt() else (height * 0.86f).toInt())
            .coerceAtLeast(startY + 1)

        val stepX = ((endX - startX) / 32).coerceAtLeast(1)
        val stepY = ((endY - startY) / 32).coerceAtLeast(1)

        val bucketCount = 36
        val hueCounts = IntArray(bucketCount)
        val hueScores = FloatArray(bucketCount)
        val hueRedSum = FloatArray(bucketCount)
        val hueGreenSum = FloatArray(bucketCount)
        val hueBlueSum = FloatArray(bucketCount)
        val hueWeightSum = FloatArray(bucketCount)

        var whitePixels = 0
        var whiteR = 0f
        var whiteG = 0f
        var whiteB = 0f

        var darkGrayPixels = 0
        var darkGrayR = 0f
        var darkGrayG = 0f
        var darkGrayB = 0f

        var totalSampled = 0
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

                if (light < 0.04f) continue

                totalSampled++
                val r = ((pixel ushr 16) and 0xFF).toFloat()
                val g = ((pixel ushr 8) and 0xFF).toFloat()
                val b = (pixel and 0xFF).toFloat()

                // Bright white / light silver cover pixels
                if (sat < 0.22f && light >= 0.74f) {
                    whitePixels++
                    whiteR += r
                    whiteG += g
                    whiteB += b
                } else if (sat < 0.16f) {
                    darkGrayPixels++
                    darkGrayR += r
                    darkGrayG += g
                    darkGrayB += b
                } else {
                    val bucket = ((hue / 10f).toInt()).coerceIn(0, bucketCount - 1)
                    // Area-first weighting: 1.0 base + mild saturation factor so large
                    // purple/blue backgrounds beat tiny high-saturation yellow/red text.
                    val coolBoost = if (hue in 215f..330f) 1.20f else 1.0f
                    val weight = (1.0f + sat * 0.55f) * coolBoost

                    hueCounts[bucket]++
                    hueScores[bucket] += weight
                    hueRedSum[bucket] += r * weight
                    hueGreenSum[bucket] += g * weight
                    hueBlueSum[bucket] += b * weight
                    hueWeightSum[bucket] += weight
                }
            }
        }

        if (totalSampled == 0) return DynamicAlbumColors.Default.seed

        // White / light cover check (e.g., Panchadara Bomma)
        if (whitePixels.toFloat() / totalSampled >= 0.32f && whitePixels > 0) {
            return Color(
                red = (whiteR / whitePixels / 255f).coerceIn(0f, 1f),
                green = (whiteG / whitePixels / 255f).coerceIn(0f, 1f),
                blue = (whiteB / whitePixels / 255f).coerceIn(0f, 1f)
            )
        }

        // Smooth neighboring hue buckets (prevents purple/violet gradients from splitting)
        var bestBucket = -1
        var bestSmoothedScore = 0f
        for (i in 0 until bucketCount) {
            val prev = (i - 1 + bucketCount) % bucketCount
            val next = (i + 1) % bucketCount
            val smoothed = hueScores[i] + 0.45f * (hueScores[prev] + hueScores[next])
            if (smoothed > bestSmoothedScore && hueWeightSum[i] > 0f) {
                bestSmoothedScore = smoothed
                bestBucket = i
            }
        }

        if (bestBucket >= 0 && hueWeightSum[bestBucket] > 0f) {
            val prev = (bestBucket - 1 + bucketCount) % bucketCount
            val next = (bestBucket + 1) % bucketCount
            val clusterPixels = hueCounts[bestBucket] + hueCounts[prev] + hueCounts[next]

            // Ensure the winning color actually covers meaningful area (>= 10% of image)
            if (clusterPixels.toFloat() / totalSampled >= 0.10f ||
                (whitePixels + darkGrayPixels).toFloat() / totalSampled < 0.70f
            ) {
                val w = hueWeightSum[bestBucket]
                return Color(
                    red = (hueRedSum[bestBucket] / w / 255f).coerceIn(0f, 1f),
                    green = (hueGreenSum[bestBucket] / w / 255f).coerceIn(0f, 1f),
                    blue = (hueBlueSum[bestBucket] / w / 255f).coerceIn(0f, 1f)
                )
            }
        }

        if (whitePixels >= darkGrayPixels && whitePixels > 0) {
            return Color(
                red = (whiteR / whitePixels / 255f).coerceIn(0f, 1f),
                green = (whiteG / whitePixels / 255f).coerceIn(0f, 1f),
                blue = (whiteB / whitePixels / 255f).coerceIn(0f, 1f)
            )
        }

        if (darkGrayPixels > 0) {
            return Color(
                red = (darkGrayR / darkGrayPixels / 255f).coerceIn(0f, 1f),
                green = (darkGrayG / darkGrayPixels / 255f).coerceIn(0f, 1f),
                blue = (darkGrayB / darkGrayPixels / 255f).coerceIn(0f, 1f)
            )
        }

        return DynamicAlbumColors.Default.seed
    }
}

@Composable
fun rememberDynamicAlbumColors(
    imageUrl: String?,
    fallbackUrl: String? = null
): DynamicAlbumColors {
    val context = LocalContext.current
    var targetPalette by remember { mutableStateOf(DynamicAlbumColors.Default) }

    LaunchedEffect(imageUrl, fallbackUrl) {
        if (imageUrl.isNullOrBlank() && fallbackUrl.isNullOrBlank()) {
            targetPalette = DynamicAlbumColors.Default
        } else {
            val extracted = AlbumColorExtractor.extractSeedColor(context, imageUrl, fallbackUrl)
            targetPalette = if (extracted != null) {
                DynamicAlbumColors.fromSeed(extracted)
            } else {
                DynamicAlbumColors.Default
            }
        }
    }

    return targetPalette
}