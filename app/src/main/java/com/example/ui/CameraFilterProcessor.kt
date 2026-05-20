package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

data class CameraFilter(
    val name: String,
    val description: String,
    val brightness: Float = 0.0f,    // Offset from -100f to 100f
    val contrast: Float = 1.0f,      // Scale from 0.5f to 2.0f
    val saturation: Float = 1.0f,    // Scale from 0.0f to 2.0f
    val temperature: Float = 0.0f,   // Shift from -0.5f to 0.5f (Warm/Cool)
    val tint: Float = 0.0f,          // Shift from -0.5f to 0.5f (Magenta/Green)
    val exposure: Float = 1.0f       // Scale from 0.5f to 2.0f (Exposure multiplier)
) {
    companion object {
        val presets = listOf(
            CameraFilter(
                name = "AEL Standard",
                description = "Couleurs naturelles GCam et détails optimisés",
                brightness = 0.0f,
                contrast = 1.0f,
                saturation = 1.0f,
                temperature = 0.0f,
                tint = 0.0f,
                exposure = 1.0f
            ),
            CameraFilter(
                name = "Vivid HDR+",
                description = "Contraste accentué et saturation éclatante",
                brightness = 5.0f,
                contrast = 1.25f,
                saturation = 1.35f,
                temperature = 0.05f,
                tint = 0.0f,
                exposure = 1.1f
            ),
            CameraFilter(
                name = "Portra Retro",
                description = "Ton chaud nostalgique, style argentique doux",
                brightness = 10.0f,
                contrast = 0.85f,
                saturation = 0.8f,
                temperature = 0.2f,
                tint = 0.05f,
                exposure = 1.05f
            ),
            CameraFilter(
                name = "Leica Mono",
                description = "Noir et blanc contrasté, ombres profondes",
                brightness = -5.0f,
                contrast = 1.5f,
                saturation = 0.0f,
                temperature = 0.0f,
                tint = 0.0f,
                exposure = 0.95f
            ),
            CameraFilter(
                name = "Cyber Night",
                description = "Tons futuristes bleutés avec éclats roses-violet",
                brightness = -10.0f,
                contrast = 1.2f,
                saturation = 1.3f,
                temperature = -0.3f,
                tint = 0.25f,
                exposure = 0.9f
            ),
            CameraFilter(
                name = "Warm Sunset",
                description = "Reflets dorés chauds d'un contre-jour de fin d'après-midi",
                brightness = 15.0f,
                contrast = 1.05f,
                saturation = 1.2f,
                temperature = 0.35f,
                tint = -0.05f,
                exposure = 1.15f
            ),
            CameraFilter(
                name = "Cinematic Forest",
                description = "Verts profonds désaturés et ombres froides théâtrales",
                brightness = -5.0f,
                contrast = 1.15f,
                saturation = 0.85f,
                temperature = -0.1f,
                tint = -0.2f,
                exposure = 1.0f
            )
        )
    }
}

object CameraFilterProcessor {

    /**
     * Builds a 20-element FloatArray compatible with android.graphics.ColorMatrix and Compose ColorMatrix.
     * Takes brightness, contrast, saturation, temperature, tint, and exposure into account.
     */
    fun buildColorMatrixArray(
        brightness: Float,      // -100f to +100f
        contrast: Float,        // 0.5f to 2.0f
        saturation: Float,      // 0.0f to 2.0f
        temperature: Float,     // -0.5f to +0.5f (Warm is positive, Cool is negative)
        tint: Float,            // -0.5f to +0.5f (Magenta is positive, Green is negative)
        exposure: Float         // 0.5f to 2.0f (multiplier)
    ): FloatArray {

        // Start with Identity Matrix
        var rS = exposure
        var gS = exposure
        var bS = exposure

        // 1. Apply Temperature (Warm/Cool)
        if (temperature > 0) {
            rS *= (1.0f + temperature * 0.4f)
            bS *= (1.0f - temperature * 0.2f)
        } else if (temperature < 0) {
            rS *= (1.0f + temperature * 0.2f)
            bS *= (1.0f - temperature * 0.4f)
        }

        // 2. Apply Tint (Green / Magenta)
        if (tint > 0) {
            // Magenta-ish: raise Red/Blue, reduce Green slightly
            rS *= (1.0f + tint * 0.15f)
            bS *= (1.0f + tint * 0.15f)
            gS *= (1.0f - tint * 0.2f)
        } else if (tint < 0) {
            // Greenish: raise Green, reduce Red/Blue
            gS *= (1.0f - tint * 0.3f)
            rS *= (1.0f + tint * 0.15f)
            bS *= (1.0f + tint * 0.15f)
        }

        // 3. Apply Saturation Matrix parameters
        val rWeight = 0.213f
        val gWeight = 0.715f
        val bWeight = 0.072f

        val oneMinusSat = 1.0f - saturation

        // Base saturation row variables
        val srR = rWeight * oneMinusSat
        val srG = gWeight * oneMinusSat
        val srB = bWeight * oneMinusSat

        // Combined weights with color multipliers
        val m00 = (srR + saturation) * rS
        val m01 = srG * rS
        val m02 = srB * rS

        val m05 = srR * gS
        val m06 = (srG + saturation) * gS
        val m07 = srB * gS

        val m10 = srR * bS
        val m11 = srG * bS
        val m12 = (srB + saturation) * bS

        // Contrast scale & translation
        // Scaling around middle grey (128 out of 255)
        var translateOffset = (1.0f - contrast) * 128f + brightness

        // Construct 4x5 ColorMatrix
        return floatArrayOf(
            m00 * contrast, m01 * contrast, m02 * contrast, 0.0f, translateOffset,
            m05 * contrast, m06 * contrast, m07 * contrast, 0.0f, translateOffset,
            m10 * contrast, m11 * contrast, m12 * contrast, 0.0f, translateOffset,
            0.0f,           0.0f,           0.0f,           1.0f, 0.0f
        )
    }

    /**
     * Applies the custom color matrix settings directly to a Bitmap and returns a new Bitmap.
     */
    fun applyColorMatrixToBitmap(
        src: Bitmap,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        temperature: Float,
        tint: Float,
        exposure: Float
    ): Bitmap {
        val matrixArray = buildColorMatrixArray(
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            temperature = temperature,
            tint = tint,
            exposure = exposure
        )
        val dest = Bitmap.createBitmap(src.width, src.height, src.config ?: Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dest)
        val paint = Paint()
        paint.isAntiAlias = true
        paint.colorFilter = ColorMatrixColorFilter(matrixArray)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return dest
    }
}
