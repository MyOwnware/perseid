package app.myownware.perseid.core.report

import java.net.URI

internal data class ErrorReport(
    val site: String?,
    val type: String,
    val detail: String?,
    val appVersion: String,
    val engineVersion: String,
    val androidVersion: String,
    val device: String,
) {
    fun text(): String =
        listOf(
            "Site: ${site ?: "-"}",
            "Error: $type",
            "Details: ${detail ?: "-"}",
            "App: $appVersion",
            "Engine: $engineVersion",
            "Android: $androidVersion",
            "Device: $device",
        ).joinToString("\n")
}

internal fun siteOf(url: String): String? =
    runCatching { URI(url.trim()).host }
        .getOrNull()
        ?.lowercase()
        ?.removePrefix("www.")

/** The engine's error line without links, media IDs, paths or the given private text. */
internal fun technicalLine(
    failure: Throwable?,
    private: List<String> = emptyList(),
): String? {
    val message =
        generateSequence(failure, Throwable::cause)
            .mapNotNull { it.message?.takeIf(String::isNotBlank) }
            .lastOrNull()
            ?: return failure?.let { it::class.simpleName }
    val lines = message.lines().map(String::trim).filter(String::isNotEmpty)
    val line = lines.lastOrNull { it.startsWith("ERROR:") } ?: lines.first()
    return cleanLine(line, private).takeIf(String::isNotEmpty)
}

private fun cleanLine(
    line: String,
    private: List<String>,
): String {
    var text = private.filter(String::isNotBlank).fold(line) { acc, value -> acc.replace(value, "<private>") }
    text = text.removePrefix("ERROR:").trim().replace(ReportBoilerplate, "")
    val id = MediaId.find(text)?.groupValues?.get(2)
    if (id != null) {
        text = text.replaceFirst(MediaId, "$1").replace(id, "<id>")
    }
    text = text.replace(Link, "<link>").replace(FilePath, "<path>")
    return text.replace(Spaces, " ").trim().take(MAX_DETAIL_LENGTH)
}

// "[youtube] dQw4w9WgXcQ: ..." or "300451: ...": the media ID is part of the link.
private val MediaId = Regex("""^((?:\[[^\]]+] )?)([\w-]*\d[\w-]*): """)
private val ReportBoilerplate = Regex("""[;,.]?\s*please report this issue.*""", RegexOption.IGNORE_CASE)
private val Link = Regex("""\b[a-z][a-z0-9+.-]*://\S+""", RegexOption.IGNORE_CASE)
private val FilePath = Regex("""(?:/[^\s/'"]+){2,}""")
private val Spaces = Regex("""\s+""")
private const val MAX_DETAIL_LENGTH = 200
