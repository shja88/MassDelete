package com.just4apps.delete

// Logic without Android dependencies, so it can be unit tested.

/** @param dateMs when it was taken, or last modified if that's unknown */
data class MediaFile(
    val id: Long,
    val isVideo: Boolean,
    val path: String,
    val dateMs: Long,
    val sizeBytes: Long
) {
    val name: String get() = path.substringAfterLast('/')
    val folder: String get() = path.substringBeforeLast('/', "")
}

data class Folder(val path: String, val fileCount: Int)

enum class SortOrder { NEWEST_FIRST, OLDEST_FIRST, LARGEST_FIRST, SMALLEST_FIRST, NAME_A_TO_Z, NAME_Z_TO_A }

fun List<MediaFile>.sorted(order: SortOrder): List<MediaFile> = when (order) {
    SortOrder.NEWEST_FIRST -> sortedAscending { it.dateMs }.reversed()
    SortOrder.OLDEST_FIRST -> sortedAscending { it.dateMs }
    SortOrder.LARGEST_FIRST -> sortedAscending { it.sizeBytes }.reversed()
    SortOrder.SMALLEST_FIRST -> sortedAscending { it.sizeBytes }
    SortOrder.NAME_A_TO_Z -> sortedAscending { it.name.lowercase() }
    SortOrder.NAME_Z_TO_A -> sortedAscending { it.name.lowercase() }.reversed()
}

// the id keeps the order stable for files with the same value
private fun <T : Comparable<T>> List<MediaFile>.sortedAscending(value: (MediaFile) -> T): List<MediaFile> =
    map { value(it) to it }
        .sortedWith(compareBy({ it.first }, { it.second.id }))
        .map { it.second }

fun foldersOf(files: List<MediaFile>): List<Folder> =
    files.groupingBy { it.folder }.eachCount()
        .map { (path, count) -> Folder(path, count) }
        .sortedBy { it.path.lowercase() }

/** The path inside the internal storage, or the full path for other storage such as an SD card. */
fun shortFolderPath(path: String, internalRoot: String): String =
    if (path == internalRoot) "" else path.removePrefix("$internalRoot/")
