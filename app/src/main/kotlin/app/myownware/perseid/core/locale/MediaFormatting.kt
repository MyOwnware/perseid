package app.myownware.perseid.core.locale

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.core.text.BidiFormatter
import androidx.core.text.TextDirectionHeuristicsCompat
import app.myownware.perseid.R
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

internal fun formatPercent(
    fraction: Float,
    locale: Locale,
): String {
    val digits = if (locale.language == "ar") Locale.ROOT else locale
    return NumberFormat.getPercentInstance(digits).format(fraction.toDouble())
}

internal fun formatVideoResolution(
    context: Context,
    pixels: Int,
): String {
    val digits =
        NumberFormat.getIntegerInstance(
            context.resources.configuration.locales[0]
                .westernDigits(),
        )
    digits.isGroupingUsed = false
    return context.getString(R.string.media_resolution, digits.format(pixels))
}

private const val FILE_SIZE_SCALE = 1000
private val FileSizeUnits =
    listOf(
        MeasureUnit.BYTE,
        MeasureUnit.KILOBYTE,
        MeasureUnit.MEGABYTE,
        MeasureUnit.GIGABYTE,
        MeasureUnit.TERABYTE,
    )

internal fun formatFileSize(
    context: Context,
    bytes: Long,
): String {
    var size = bytes.toDouble()
    var unit = 0
    while (size >= FILE_SIZE_SCALE && unit < FileSizeUnits.lastIndex) {
        size /= FILE_SIZE_SCALE
        unit++
    }
    val locale = context.resources.configuration.locales[0]
    return when {
        unit == 0 -> {
            val number = NumberFormat.getIntegerInstance(locale.westernDigits()).format(bytes)
            context.resources.getQuantityString(R.plurals.media_bytes, bytes.toInt(), number)
        }

        locale.language == "ar" -> {
            val number = NumberFormat.getNumberInstance(Locale.FRENCH).apply { maximumFractionDigits = 1 }
            "${number.format(size)} ${listOf("B", "KB", "MB", "GB", "TB")[unit]}"
        }

        else -> {
            val numbers =
                android.icu.text.NumberFormat
                    .getNumberInstance(locale)
            numbers.maximumFractionDigits = 1
            val formatter = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT, numbers)
            formatter.formatMeasures(Measure(size, FileSizeUnits[unit]))
        }
    }
}

internal fun formatTransferDetails(
    context: Context,
    metrics: TransferMetrics,
): String {
    val locale = context.resources.configuration.locales[0]
    val rate = ltrToken(formatFileSize(context, metrics.bytesPerSecond), locale)
    val speed = context.getString(R.string.download_speed, rate)
    val duration = formatDuration(locale, metrics.secondsRemaining)
    val remaining = context.getString(R.string.download_eta, duration)
    return context.getString(R.string.download_progress_details, speed, remaining)
}

internal fun formatDuration(
    locale: Locale,
    seconds: Long,
): String {
    val hours = TimeUnit.SECONDS.toHours(seconds)
    val minutes = TimeUnit.SECONDS.toMinutes(seconds - TimeUnit.HOURS.toSeconds(hours))
    val secondsInMinute = seconds - TimeUnit.HOURS.toSeconds(hours) - TimeUnit.MINUTES.toSeconds(minutes)
    val formatter = MeasureFormat.getInstance(locale.westernDigits(), MeasureFormat.FormatWidth.SHORT)
    val second = Measure(secondsInMinute, MeasureUnit.SECOND)
    val hour = Measure(hours, MeasureUnit.HOUR)
    val minute = Measure(minutes, MeasureUnit.MINUTE)
    return when {
        hours > 0 -> formatter.formatMeasures(hour, minute, second)
        minutes > 0 -> formatter.formatMeasures(minute, second)
        else -> formatter.formatMeasures(second)
    }
}

internal fun formatTotalDuration(
    locale: Locale,
    seconds: Long,
): String {
    val hours = TimeUnit.SECONDS.toHours(seconds)
    val minutes = TimeUnit.SECONDS.toMinutes(seconds - TimeUnit.HOURS.toSeconds(hours)).coerceAtLeast(1)
    val formatter = MeasureFormat.getInstance(locale.westernDigits(), MeasureFormat.FormatWidth.SHORT)
    val minute = Measure(minutes, MeasureUnit.MINUTE)
    if (hours == 0L) return formatter.formatMeasures(minute)
    return formatter.formatMeasures(Measure(hours, MeasureUnit.HOUR), minute)
}

internal fun formatSpeed(
    speed: Float,
    locale: Locale,
): String {
    val number = NumberFormat.getNumberInstance(locale.westernDigits()).apply { maximumFractionDigits = 2 }
    return "${number.format(speed)}\u00D7"
}

internal fun Locale.westernDigits(): Locale =
    if (language == "ar") {
        Locale
            .Builder()
            .setLocale(this)
            .setUnicodeLocaleKeyword("nu", "latn")
            .build()
    } else {
        this
    }

internal fun formatTimestamp(seconds: Long): String {
    val hours = TimeUnit.SECONDS.toHours(seconds)
    val minutes = TimeUnit.SECONDS.toMinutes(seconds - TimeUnit.HOURS.toSeconds(hours))
    val fraction = seconds - TimeUnit.HOURS.toSeconds(hours) - TimeUnit.MINUTES.toSeconds(minutes)
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, fraction)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, fraction)
    }
}

internal fun ltrToken(
    text: String,
    locale: Locale,
): String = BidiFormatter.getInstance(locale).unicodeWrap(text, TextDirectionHeuristicsCompat.LTR)
