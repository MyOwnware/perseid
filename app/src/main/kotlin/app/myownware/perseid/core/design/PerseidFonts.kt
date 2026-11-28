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

private val AppFontWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)

private val deviceFonts by lazy {
    if (Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)) xiaomiSystemFonts() else null
}

private fun xiaomiSystemFonts(): Map<FontWeight, FontFamily>? {
    // HyperOS can map generic sans-serif to a user-installed serif font.
    val systemSans = Typeface.create("roboto-flex", Typeface.NORMAL)
    return if (systemSans == Typeface.DEFAULT) {
        builtInXiaomiFonts()
    } else {
        AppFontWeights.associateWith { FontFamily(Typeface.create(systemSans, it.weight, false)) }
    }
}

private fun builtInXiaomiFonts(): Map<FontWeight, FontFamily>? {
    val files = SystemFonts.getAvailableFonts().mapNotNull(Font::getFile)
    val latin =
        files.firstOrNull { it.name == "MiSansLatinVF.ttf" }
            ?: files.firstOrNull { it.name == "Roboto-Regular.ttf" && it.startsWith(Environment.getRootDirectory()) }
            ?: return null
    val arabic = files.firstOrNull { it.name == "MiSansArabicVF.ttf" }
    return try {
        AppFontWeights.associateWith { weight ->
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
