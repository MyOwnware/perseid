package app.myownware.perseid.core.design

import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontStyle
import android.graphics.fonts.SystemFonts
import android.os.Build
import android.os.Environment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.io.IOException
import android.graphics.fonts.FontFamily as PlatformFontFamily

internal fun perseidFont(weight: FontWeight): FontFamily = deviceFonts?.get(weight) ?: FontFamily.SansSerif

private val deviceFonts by lazy {
    if (Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)) builtInXiaomiFonts() else null
}

private fun builtInXiaomiFonts(): Map<FontWeight, FontFamily>? {
    // HyperOS can map the generic sans-serif family to a user-installed serif theme font.
    val files = SystemFonts.getAvailableFonts().mapNotNull(Font::getFile)
    val latin =
        files.firstOrNull { it.name == "MiSansLatinVF.ttf" }
            ?: files.firstOrNull { it.name == "Roboto-Regular.ttf" && it.startsWith(Environment.getRootDirectory()) }
            ?: return null
    val arabic = files.firstOrNull { it.name == "MiSansArabicVF.ttf" }
    return try {
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).associateWith { weight ->
            val builder = Typeface.CustomFallbackBuilder(fontAtWeight(latin, weight.weight))
            if (arabic != null) builder.addCustomFallback(fontAtWeight(arabic, weight.weight))
            FontFamily(builder.setStyle(FontStyle(weight.weight, FontStyle.FONT_SLANT_UPRIGHT)).build())
        }
    } catch (_: IOException) {
        null
    }
}

private fun fontAtWeight(
    file: File,
    weight: Int,
): PlatformFontFamily =
    PlatformFontFamily
        .Builder(
            Font
                .Builder(file)
                .setWeight(weight)
                .setFontVariationSettings("'wght' $weight")
                .build(),
        ).build()
