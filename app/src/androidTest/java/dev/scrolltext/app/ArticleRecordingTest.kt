package dev.scrolltext.app

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.scrolltext.app.data.Article
import dev.scrolltext.app.data.ArticleStore
import dev.scrolltext.app.data.JobConfig
import dev.scrolltext.app.processing.VideoFrames
import dev.scrolltext.app.processing.VideoProcessor
import dev.scrolltext.core.Crop
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Optional local benchmark. Input MP4s and reports stay in the test device's app directory. */
@RunWith(AndroidJUnit4::class)
class ArticleRecordingTest {
    @Test fun extractOffline() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val cases = args.getString("articles")
        assumeTrue("Specify recording names with -e articles", !cases.isNullOrBlank())
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.INTERNET))
        val dir = requireNotNull(context.getExternalFilesDir(null))
        val store = ArticleStore(context)
        val crop = Crop(0.0, args.getString("cropTop")?.toDouble() ?: 100.0 / 1120,
            1.0, args.getString("cropBottom")?.toDouble() ?: 1020.0 / 1120)
        for (name in requireNotNull(cases).split(',')) {
            require(name.matches(Regex("[a-zA-Z0-9_-]+")))
            val uri = Uri.fromFile(File(dir, "$name.mp4"))
            val duration = VideoFrames(context, uri).use { it.durationMs }
            val config = JobConfig(uri.toString(), name, crop, 0, duration, args.getString("math") == "true")
            val article = Article(title = name, config = config)
            try {
                VideoProcessor(context, store).run(article) {}
                val saved = store.load(article.id)
                assertEquals("complete", saved.status)
                assertTrue(saved.lines.filter { it.source.isNotEmpty() }.all { store.source(saved.id, it.source).isFile })
                File(dir, "$name.json").writeText(store.toJson(saved).toString())
                val export = store.export(saved, "md")
                try { export.copyTo(File(dir, "$name.md"), overwrite = true) } finally { export.delete() }
            } finally {
                store.folder(article.id).deleteRecursively()
            }
        }
    }
}
