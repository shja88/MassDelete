package com.just4apps.delete

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource
import java.io.File
import java.io.OutputStream

/** Adds test files in their own folder, and removes them after each test. */
class TestDevice : ExternalResource() {
    val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Suppress("DEPRECATION")
    private val folderFile = File(Environment.getExternalStorageDirectory(), "Pictures/MassDeleteTest")
    val folder: String = folderFile.path
    private val uris = mutableListOf<Uri>()

    override fun after() {
        uris.forEach {
            try {
                context.contentResolver.delete(it, null, null)
            } catch (_: SecurityException) {
                // the test already deleted it
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            folderFile.deleteRecursively()
        }
    }

    /** Adds images named 0.png, 1.png and so on. The first one is the oldest. */
    fun addImages(count: Int): List<Uri> = List(count) { index ->
        add("$index.png", "image/png", isVideo = false, dateMs = 1_600_000_000_000 + index * 60_000L) { output ->
            Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
                .apply { eraseColor(Color.HSVToColor(floatArrayOf(index * 47f % 360, 1f, 1f))) }
                .compress(Bitmap.CompressFormat.PNG, 100, output)
        }
    }

    fun addVideo(): Uri = add("video.mp4", "video/mp4", isVideo = true, dateMs = 1_500_000_000_000) { output ->
        InstrumentationRegistry.getInstrumentation().context.assets.open("video.mp4").use { it.copyTo(output) }
    }

    private fun add(name: String, type: String, isVideo: Boolean, dateMs: Long, write: (OutputStream) -> Unit): Uri {
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, type)
            put(MediaStore.Images.Media.DATE_TAKEN, dateMs)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/MassDeleteTest")
        } else {
            val file = File(folderFile.apply { mkdirs() }, name)
            file.outputStream().use(write)
            @Suppress("DEPRECATION")
            values.put(MediaStore.MediaColumns.DATA, file.path)
            values.put(MediaStore.MediaColumns.SIZE, file.length())
        }
        val uri = context.contentResolver.insert(collection, values)!!
        uris += uri
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.openOutputStream(uri)!!.use(write)
            // the date may be replaced while the file is scanned
            context.contentResolver.update(uri, values.apply { remove(MediaStore.MediaColumns.RELATIVE_PATH) }, null, null)
        }
        return uri
    }

    /** The names of the test files that are left, not including the trash. */
    fun remainingNames(): Set<String> =
        context.queryMediaFiles()!!.filter { it.folder == folder }.map { it.name }.toSet()

    fun isInTrash(uri: Uri): Boolean {
        val options = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, "_id = ${ContentUris.parseId(uri)}")
        }
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        return context.contentResolver.query(collection, arrayOf("_id"), options, null)!!.use { it.count == 1 }
    }
}

/** Answers the system's own delete confirmation, which exists since Android 11. */
fun answerSystemDialog(button: String) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    waitUntil("the system's $button button is pressed") {
        automation.rootInActiveWindow
            ?.takeIf { it.packageName != InstrumentationRegistry.getInstrumentation().targetContext.packageName }
            ?.findAccessibilityNodeInfosByText(button)
            // the question contains the word too
            ?.firstOrNull { it.text?.toString() == button && it.isClickable }
            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }
}

fun waitUntil(description: String, timeoutMs: Long = 10_000, condition: () -> Boolean) {
    val end = SystemClock.uptimeMillis() + timeoutMs
    while (!condition()) {
        if (SystemClock.uptimeMillis() > end) {
            throw AssertionError("Timed out waiting until $description")
        }
        SystemClock.sleep(50)
    }
}

fun <A : android.app.Activity, T> ActivityScenario<A>.read(block: (A) -> T): T {
    var result: Result<T>? = null
    onActivity { activity -> result = runCatching { block(activity) } }
    return result!!.getOrThrow()
}
