package com.just4apps.delete

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerSessionTest {

    private fun session(count: Int, position: Int = 0, vararg ticked: Long): ViewerSession {
        val files = (0L until count).map { MediaFile(it, false, "/a/$it.jpg", dateMs = it, sizeBytes = 10) }
        return ViewerSession(files, position, files.filter { it.id in ticked }.associateBy { it.id })
    }

    private fun ViewerSession.delete(vararg ids: Long) = keepOnly(files.map { it.id }.toSet() - ids.toSet())

    @Test
    fun ticking_addsAndRemovesTheCurrentFile() {
        val ticked = session(3).setCurrentTicked(true).moveTo(2).setCurrentTicked(true)
        assertEquals(setOf(0L, 2L), ticked.ticked.keys)
        assertEquals(20L, ticked.tickedBytes)
        assertTrue(ticked.isCurrentTicked)

        val unticked = ticked.setCurrentTicked(false)
        assertEquals(setOf(0L), unticked.ticked.keys)
        assertFalse(unticked.isCurrentTicked)
    }

    @Test
    fun moveTo_ignoresPositionsOutsideTheList() {
        val session = session(3, position = 1)
        assertEquals(1, session.moveTo(3).position)
        assertEquals(1, session.moveTo(-1).position)
    }

    @Test
    fun deletingEarlierFiles_staysOnTheCurrentFile() {
        val result = session(6, position = 4, 0, 2).delete(0, 2)
        assertEquals(4L, result.current?.id)
        assertEquals(2, result.position)
        assertTrue(result.ticked.isEmpty())
    }

    @Test
    fun deletingLaterFiles_staysOnTheCurrentFile() {
        assertEquals(1L, session(6, position = 1).delete(3, 5).current?.id)
    }

    @Test
    fun deletingTheCurrentFile_continuesWithTheNextOne() {
        assertEquals(4L, session(6, position = 2).delete(1, 2, 3).current?.id)
    }

    @Test
    fun deletingTheLastFiles_continuesWithTheNewLastFile() {
        val result = session(5, position = 4).delete(3, 4)
        assertEquals(2L, result.current?.id)
        assertFalse(result.hasNext)
    }

    @Test
    fun deletingEverything_leavesNoCurrentFile() {
        val result = session(2, position = 1, 0, 1).delete(0, 1)
        assertNull(result.current)
        assertFalse(result.hasPrevious)
        assertFalse(result.hasNext)
    }

    @Test
    fun filesThatWerentDeleted_stayTicked() {
        assertEquals(setOf(1L), session(4, position = 3, 0, 1).delete(0).ticked.keys)
    }

    @Test
    fun review_showsTheTickedFilesInViewingOrder() {
        val review = session(6, position = 3, 4, 0, 2).startReview()
        assertEquals(listOf(0L, 2L, 4L), review.reviewFiles.map { it.id })
        assertEquals(review.reviewFiles, review.reviewTicked)
        assertFalse(session(3).startReview().isReviewing)
    }

    @Test
    fun untickingInReview_keepsTheFileThere() {
        val unticked = session(4, position = 0, 1, 2).startReview().toggleReviewed(1)
        assertEquals(listOf(1L, 2L), unticked.reviewFiles.map { it.id })
        assertEquals(listOf(2L), unticked.reviewTicked.map { it.id })
        assertEquals(listOf(1L, 2L), unticked.toggleReviewed(1).reviewTicked.map { it.id })
    }

    @Test
    fun closingReview_keepsOrDropsTheChanges() {
        val review = session(4, position = 0, 1, 2).startReview().toggleReviewed(1)
        assertEquals(setOf(2L), review.closeReview(keepChanges = true).ticked.keys)
        assertEquals(setOf(1L, 2L), review.closeReview(keepChanges = false).ticked.keys)
        assertFalse(review.closeReview(keepChanges = true).isReviewing)
    }

    @Test
    fun deletingFromReview_staysOpenWhileFilesAreLeft() {
        val review = session(5, position = 3, 0, 1, 2).startReview().toggleReviewed(1)
        val result = review.delete(0, 2)
        assertTrue(result.isReviewing)
        assertEquals(listOf(1L), result.reviewFiles.map { it.id })
        assertTrue(result.reviewTicked.isEmpty())
        assertEquals(3L, result.current?.id)

        assertFalse(review.delete(0, 1, 2).isReviewing)
    }
}
