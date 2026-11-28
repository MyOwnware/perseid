package app.myownware.perseid.core.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.myownware.perseid.R
import app.myownware.perseid.core.download.DownloadJob

@Composable
internal fun downloadTitle(job: DownloadJob): String {
    val site = LegacyFallbackTitle.matchEntire(job.title)?.groupValues?.get(1) ?: return job.title
    return if (job.author.isNullOrBlank()) {
        stringResource(R.string.preview_title_site, site)
    } else {
        stringResource(R.string.preview_title_by, site, job.author)
    }
}

private val LegacyFallbackTitle = Regex("""(.+?) video #[\w-]+""", RegexOption.IGNORE_CASE)
