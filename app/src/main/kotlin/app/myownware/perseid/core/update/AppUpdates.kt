package app.myownware.perseid.core.update

import android.content.SharedPreferences
import androidx.core.content.edit
import app.myownware.perseid.core.engine.fetchFromGithub
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException

internal data class AppRelease(
    val version: String,
    val apk: String,
    val page: String,
)

internal data class UpdateState(
    val automatic: Boolean = false,
    val available: AppRelease? = null,
    val dismissed: String? = null,
) {
    val banner get() = available?.takeIf { it.version != dismissed }
}

/** Finds newer Perseid releases on GitHub, only when asked or, if the user turned it on, once a day. */
internal class AppUpdates(
    private val storage: SharedPreferences,
    private val current: String,
    private val latest: () -> AppRelease? = ::latestAppRelease,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val values = MutableStateFlow(read())
    val state = values.asStateFlow()

    fun setAutomatic(enabled: Boolean) = save { putBoolean(AUTOMATIC, enabled) }

    fun dismiss(version: String) = save { putString(DISMISSED, version) }

    /** Returns the newer release, or null when Perseid is up to date. */
    suspend fun check(): AppRelease? {
        val release = withContext(Dispatchers.IO) { latest() }?.takeIf { isNewerVersion(it.version, current) }
        save {
            putLong(CHECKED_AT, clock())
            putString(VERSION, release?.version)
            putString(APK, release?.apk)
            putString(PAGE, release?.page)
        }
        return release
    }

    suspend fun checkIfDue() {
        if (!values.value.automatic || clock() - storage.getLong(CHECKED_AT, 0) < DAY_MS) return
        try {
            check()
        } catch (_: IOException) {
            // The next opening after a day tries again; nothing to show for a missed automatic check.
        }
    }

    private fun save(change: SharedPreferences.Editor.() -> Unit) {
        storage.edit(action = change)
        values.value = read()
    }

    private fun read(): UpdateState {
        val apk = storage.getString(APK, null)
        val page = storage.getString(PAGE, null)
        val release =
            storage
                .getString(VERSION, null)
                ?.takeIf { apk != null && page != null && isNewerVersion(it, current) }
                ?.let { AppRelease(it, checkNotNull(apk), checkNotNull(page)) }
        return UpdateState(storage.getBoolean(AUTOMATIC, false), release, storage.getString(DISMISSED, null))
    }
}

internal fun latestAppRelease(): AppRelease? =
    parseAppRelease(ObjectMapper().readTree(fetchFromGithub("$API/releases/latest", MAX_RELEASE_BYTES)))

internal fun parseAppRelease(release: JsonNode): AppRelease? {
    val tag = release.path("tag_name").asText()
    val page = release.path("html_url").asText()
    val apk =
        release.path("assets").map { it.path("browser_download_url").asText() }.firstOrNull {
            it.startsWith("$REPOSITORY/releases/download/$tag/") && it.endsWith(APK_SUFFIX)
        }
    val valid = TAG.matches(tag) && page.startsWith("$REPOSITORY/releases/") && apk != null
    return if (valid) AppRelease(tag.removePrefix("v"), checkNotNull(apk), page) else null
}

/** Compares MAJOR.MINOR.PATCH; anything after the numbers, like "-dev", is ignored. */
internal fun isNewerVersion(
    candidate: String,
    current: String,
): Boolean {
    val next = versionNumbers(candidate) ?: return false
    val installed = versionNumbers(current) ?: listOf(0, 0, 0)
    return next.zip(installed).firstOrNull { (a, b) -> a != b }?.let { (a, b) -> a > b } == true
}

private fun versionNumbers(version: String): List<Int>? =
    VERSION_NUMBERS
        .find(version)
        ?.groupValues
        ?.drop(1)
        ?.map(String::toInt)

private const val REPOSITORY = "https://github.com/MyOwnware/perseid"
private const val API = "https://api.github.com/repos/MyOwnware/perseid"
private const val APK_SUFFIX = "-arm64.apk"
private const val MAX_RELEASE_BYTES = 512L * 1024
private const val DAY_MS = 24L * 60 * 60 * 1000
private const val AUTOMATIC = "automatic"
private const val CHECKED_AT = "checked_at"
private const val VERSION = "version"
private const val APK = "apk"
private const val PAGE = "page"
private const val DISMISSED = "dismissed"
private val TAG = Regex("""v\d+\.\d+\.\d+""")
private val VERSION_NUMBERS = Regex("""^v?(\d+)\.(\d+)\.(\d+)""")
