package app.myownware.perseid.benchmark

import android.content.ContentUris
import android.content.ContentValues
import android.os.Bundle
import android.provider.MediaStore
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import app.myownware.perseid.PerseidApp
import app.myownware.perseid.core.download.DOWNLOAD_PATH
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.locale.AppLanguage
import app.myownware.perseid.core.locale.changeAppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LibraryFixtureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        changeAppLanguage(this, AppLanguage.English)
        val status = TextView(this)
        setContentView(status)
        lifecycleScope.launch {
            val cleanup = intent.getBooleanExtra("cleanup", false)
            withContext(Dispatchers.IO) {
                if (cleanup) removeFixtures() else seedLibrary()
            }
            status.text = if (cleanup) "Library fixture removed" else "Library fixture ready"
        }
    }

    private suspend fun removeFixtures() {
        val container = (application as PerseidApp).container
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val ids = arrayOf(MediaStore.Downloads._ID)
        val selection = "relative_path = ? AND owner_package_name = ? AND _display_name LIKE ?"
        val arguments = arrayOf(DOWNLOAD_PATH, packageName, "Benchmark clip %.mp4")
        val fixtures =
            checkNotNull(contentResolver.query(collection, ids, selection, arguments, null)).use { rows ->
                buildList {
                    while (rows.moveToNext()) add(ContentUris.withAppendedId(collection, rows.getLong(0)))
                }
            }
        fixtures.forEach { contentResolver.delete(it, null, null) }
        container.library.reconcile()
    }

    private suspend fun seedLibrary() {
        val container = (application as PerseidApp).container
        if (container.library.items
                .first()
                .size >= ITEM_COUNT
        ) {
            return
        }
        for (index in 1..ITEM_COUNT) {
            val id = "fixture-$index"
            if (container.downloadDao.observe(id).first() != null) continue
            val title = "Benchmark clip $index"
            val values =
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$title.mp4")
                    put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, DOWNLOAD_PATH)
                }
            val uri = checkNotNull(contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            checkNotNull(contentResolver.openOutputStream(uri)).close()
            container.downloadDao.insert(
                DownloadJob(
                    id,
                    "",
                    MediaType.Video,
                    "",
                    title,
                    null,
                    "",
                    null,
                    0,
                    JobState.Saved,
                    contentUri = uri.toString(),
                    mimeType = "video/mp4",
                    finishedAt = index.toLong(),
                    sizeBytes = 0,
                ),
            )
        }
    }

    private companion object {
        const val ITEM_COUNT = 60
    }
}
