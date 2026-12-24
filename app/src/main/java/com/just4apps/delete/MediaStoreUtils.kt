package com.just4apps.delete

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File

// The system rejects bigger delete requests
const val MAX_FILES_PER_REQUEST = 2000

val MediaFile.uri: Uri
    get() = ContentUris.withAppendedId(collectionUri(isVideo), id)

private fun collectionUri(isVideo: Boolean): Uri =
    if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI

/**
 * Returns the photos and videos the app can access, or null if the system couldn't list them.
 * Files in the trash aren't included. Slow on big galleries, don't call it on the main thread.
 */
fun Context.queryMediaFiles(): List<MediaFile>? {
    val images = queryCollection(isVideo = false) ?: return null
    val videos = queryCollection(isVideo = true) ?: return null
    return images + videos
}

private fun Context.queryCollection(isVideo: Boolean): List<MediaFile>? {
    // these columns have the same names for images and videos
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATA,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.DATE_MODIFIED,
        MediaStore.Images.Media.SIZE
    )
    return contentResolver.query(collectionUri(isVideo), projection, null, null, null)?.use { cursor ->
        val files = ArrayList<MediaFile>(cursor.count)
        while (cursor.moveToNext()) {
            val dateTakenMs = cursor.getLong(2)
            files += MediaFile(
                id = cursor.getLong(0),
                isVideo = isVideo,
                path = cursor.getString(1).orEmpty(),
                dateMs = if (dateTakenMs > 0) dateTakenMs else cursor.getLong(3) * 1000,
                sizeBytes = cursor.getLong(4)
            )
        }
        files
    }
}

fun Context.folderLabel(path: String): String {
    if (path.isEmpty()) {
        return getString(R.string.folder_unknown)
    }
    @Suppress("DEPRECATION")
    val internalRoot = Environment.getExternalStorageDirectory().path
    return shortFolderPath(path, internalRoot).ifEmpty { getString(R.string.folder_internal_root) }
}

/** Asks the system to delete the files or move them to the trash. Apps can't do it themselves since Android 11. */
@RequiresApi(Build.VERSION_CODES.R)
fun Context.createRemoveRequest(files: List<MediaFile>, moveToTrash: Boolean): PendingIntent {
    val uris = files.map { it.uri }
    return if (moveToTrash) {
        MediaStore.createTrashRequest(contentResolver, uris, true)
    } else {
        MediaStore.createDeleteRequest(contentResolver, uris)
    }
}

/** Permanently deletes the files, on Android 10 and older. Files that can't be deleted are left as they are. */
fun Context.deleteDirectly(files: List<MediaFile>) {
    files.forEach {
        val file = File(it.path)
        // the gallery entry is removed only after its file, so a failure isn't hidden
        if (file.delete() || !file.exists()) {
            contentResolver.delete(it.uri, null, null)
        }
    }
}
