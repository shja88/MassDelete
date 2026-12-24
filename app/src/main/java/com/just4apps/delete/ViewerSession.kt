package com.just4apps.delete

// Logic without Android dependencies, so it can be unit tested.

/**
 * The files being viewed, the current position and the files that are ticked for deletion.
 *
 * @param reviewUnticked the ticked files that were unticked on the review screen, null while it's closed.
 *   They stay in [ticked] until the user decides to keep the change.
 */
data class ViewerSession(
    val files: List<MediaFile>,
    val position: Int = 0,
    val ticked: Map<Long, MediaFile> = emptyMap(),
    val reviewUnticked: Set<Long>? = null
) {
    val current: MediaFile? get() = files.getOrNull(position)
    val isCurrentTicked: Boolean get() = current?.id in ticked
    val hasPrevious: Boolean get() = position > 0
    val hasNext: Boolean get() = position < files.lastIndex
    val tickedBytes: Long get() = ticked.values.sumOf { it.sizeBytes }
    val isReviewing: Boolean get() = reviewUnticked != null
    /** The files on the review screen, in the same order as in the viewer. */
    val reviewFiles: List<MediaFile> get() = if (isReviewing) files.filter { it.id in ticked } else emptyList()
    /** The files that are still ticked on the review screen. These are the ones to delete. */
    val reviewTicked: List<MediaFile> get() = reviewFiles.filter { it.id !in reviewUnticked.orEmpty() }

    fun moveTo(newPosition: Int): ViewerSession =
        if (newPosition in files.indices) copy(position = newPosition) else this

    fun setCurrentTicked(isTicked: Boolean): ViewerSession {
        val file = current ?: return this
        return copy(ticked = if (isTicked) ticked + (file.id to file) else ticked - file.id)
    }

    fun startReview(): ViewerSession = if (ticked.isEmpty()) this else copy(reviewUnticked = emptySet())

    fun toggleReviewed(id: Long): ViewerSession {
        if (reviewUnticked == null || id !in ticked) {
            return this
        }
        return copy(reviewUnticked = if (id in reviewUnticked) reviewUnticked - id else reviewUnticked + id)
    }

    /** @param keepChanges whether files that were unticked on the review screen stay unticked in the viewer */
    fun closeReview(keepChanges: Boolean): ViewerSession = copy(
        ticked = if (keepChanges) ticked - reviewUnticked.orEmpty() else ticked,
        reviewUnticked = null
    )

    /**
     * Removes the files that don't exist anymore. Stays on the current file. If it's gone, continues with
     * the file that came after it, or with the last file if there is none.
     * The review screen stays open as long as it has files left.
     */
    fun keepOnly(existingIds: Set<Long>): ViewerSession {
        val remaining = files.filter { it.id in existingIds }
        if (remaining.size == files.size) {
            return this
        }
        val remainingBefore = files.subList(0, position).count { it.id in existingIds }
        val remainingTicked = ticked.filterKeys { it in existingIds }
        return ViewerSession(
            files = remaining,
            position = remainingBefore.coerceAtMost(remaining.lastIndex).coerceAtLeast(0),
            ticked = remainingTicked,
            reviewUnticked = if (remainingTicked.isEmpty()) null else reviewUnticked?.intersect(remainingTicked.keys)
        )
    }
}
