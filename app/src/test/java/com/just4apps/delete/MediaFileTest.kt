package com.just4apps.delete

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaFileTest {

    private fun file(id: Long, path: String = "/storage/emulated/0/DCIM/$id.jpg", dateMs: Long = 0, sizeBytes: Long = 1) =
        MediaFile(id, isVideo = false, path = path, dateMs = dateMs, sizeBytes = sizeBytes)

    @Test
    fun nameAndFolder_comeFromThePath() {
        val file = file(1, "/storage/emulated/0/DCIM/Camera/a.jpg")
        assertEquals("a.jpg", file.name)
        assertEquals("/storage/emulated/0/DCIM/Camera", file.folder)
        assertEquals("", file(1, "").folder)
    }

    @Test
    fun sorted_byDateThenId() {
        val files = listOf(file(1, dateMs = 20), file(3, dateMs = 10), file(2, dateMs = 20))
        assertEquals(listOf(3L, 1L, 2L), files.sorted(SortOrder.OLDEST_FIRST).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), files.sorted(SortOrder.NEWEST_FIRST).map { it.id })
    }

    @Test
    fun sorted_bySizeThenId() {
        val files = listOf(file(1, sizeBytes = 5), file(2, sizeBytes = 900), file(3, sizeBytes = 5))
        assertEquals(listOf(2L, 3L, 1L), files.sorted(SortOrder.LARGEST_FIRST).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), files.sorted(SortOrder.SMALLEST_FIRST).map { it.id })
    }

    @Test
    fun sorted_byNameIgnoringCaseAndFolder() {
        val files = listOf(file(1, "/z/b.jpg"), file(2, "/y/C.jpg"), file(3, "/x/A.jpg"))
        assertEquals(listOf(3L, 1L, 2L), files.sorted(SortOrder.NAME_A_TO_Z).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), files.sorted(SortOrder.NAME_Z_TO_A).map { it.id })
    }

    @Test
    fun foldersOf_countsSubfoldersSeparately() {
        val files = listOf(file(1, "/s/b/1.jpg"), file(2, "/s/A/2.jpg"), file(3, "/s/b/3.mp4"), file(4, "/s/b/c/4.jpg"))
        assertEquals(listOf(Folder("/s/A", 1), Folder("/s/b", 2), Folder("/s/b/c", 1)), foldersOf(files))
    }

    @Test
    fun shortFolderPath_removesOnlyTheInternalStorage() {
        val root = "/storage/emulated/0"
        assertEquals("DCIM/Camera", shortFolderPath("$root/DCIM/Camera", root))
        assertEquals("", shortFolderPath(root, root))
        assertEquals("/storage/1234-5678/DCIM", shortFolderPath("/storage/1234-5678/DCIM", root))
    }
}
