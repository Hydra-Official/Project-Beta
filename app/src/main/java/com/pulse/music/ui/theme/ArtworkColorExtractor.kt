package com.pulse.music.ui.theme

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts a rich, dark Spotify-style atmospheric tint from an artwork URL using Coil 3.
 * Returns [defaultColor] immediately and updates smoothly once decoded.
 */
@Composable
fun rememberArtworkAccentColor(
    artworkUrl: String?,
    defaultColor: Color = Color(0xFF333333),
): State<Color> {
    val context = LocalContext.current
    val colorState = remember(artworkUrl) { mutableStateOf(defaultColor) }

    LaunchedEffect(artworkUrl) {
        if (artworkUrl.isNullOrBlank()) {
            colorState.value = defaultColor
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .size(48, 48)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap = result.image.toBitmap()
                extractDominantTone(bitmap)
            }.getOrNull()
        }
        if (extracted != null) {
            colorState.value = extracted
        }
    }
    return colorState
}

private fun extractDominantTone(bitmap: Bitmap): Color {
    val scaled = if (bitmap.width > 16 || bitmap.height > 16) {
        Bitmap.createScaledBitmap(bitmap, 16, 16, true)
    } else {
        bitmap
    }

    var bestR = 0L
    var bestG = 0L
    var bestB = 0L
    var totalWeight = 0.0
    val hsv = FloatArray(3)

    for (y in 0 until scaled.height) {
        for (x in 0 until scaled.width) {
            val pixel = scaled.getPixel(x, y)
            if (AndroidColor.alpha(pixel) < 128) continue
            val r = AndroidColor.red(pixel)
            val g = AndroidColor.green(pixel)
            val b = AndroidColor.blue(pixel)
            AndroidColor.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1]
            val value = hsv[2]
            // Prefer colorful mid-tones over pure white or pure black borders
            if (value < 0.08f || value > 0.94f) continue
            val weight = 0.35 + (sat * 1.8) + (1.0 - kotlin.math.abs(value - 0.5)) * 0.4
            bestR += (r * weight).toLong()
            bestG += (g * weight).toLong()
            bestB += (b * weight).toLong()
            totalWeight += weight
        }
    }

    if (scaled !== bitmap) scaled.recycle()

    if (totalWeight <= 0.0) return Color(0xFF333333)
    val raw = Color(
        red = ((bestR / totalWeight).toInt()).coerceIn(0, 255),
        green = ((bestG / totalWeight).toInt()).coerceIn(0, 255),
        blue = ((bestB / totalWeight).toInt()).coerceIn(0, 255),
    )
    // Keep it dark and moody like Spotify's dynamic backdrops
    return lerp(raw, Color(0xFF181818), 0.42f)
}

fun Color.toMiniPlayerTint(): Color = lerp(this, Color(0xFF1C1C1C), 0.55f)

fun Color.toLyricsCardTint(): Color = lerp(this, Color(0xFF2A2A2A), 0.25f)
