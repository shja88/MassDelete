package com.just4apps.delete

import android.app.Application
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What happened to the files the user asked to delete. */
data class DeletionResult(val removedCount: Int, val failedCount: Int, val isTrash: Boolean)

class ViewerViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {
    companion object {
        const val FOLDER_KEY = "folder"
        const val ORDER_KEY = "order"
        private const val STATE_KEY = "session"
        private const val STATE_CURRENT_ID = "currentId"
        private const val STATE_TICKED_IDS = "tickedIds"
        private const val STATE_REVIEW_UNTICKED_IDS = "reviewUntickedIds"
        // stays below the size limit of the saved state
        private const val MAX_SAVED_IDS = 50_000
    }

    private class Deletion(val ids: Set<Long>, val isTrash: Boolean, val requests: ArrayDeque<List<MediaFile>>)

    // null until the files are loaded
    private val mutableSession = MutableStateFlow<ViewerSession?>(null)
    val session: StateFlow<ViewerSession?> = mutableSession
    private val mutableDeletionResult = MutableStateFlow<DeletionResult?>(null)
    val deletionResult: StateFlow<DeletionResult?> = mutableDeletionResult
    private var deletion: Deletion? = null
    val isDeleting: Boolean get() = deletion != null
    val isMovingToTrash: Boolean get() = deletion?.isTrash == true

    init {
        // the system may close the app while it's in the background, and restores this when the user returns
        val restored = savedState.get<Bundle>(STATE_KEY)
        savedState.setSavedStateProvider(STATE_KEY) {
            val current = mutableSession.value
            bundleOf(
                STATE_CURRENT_ID to (current?.current?.id ?: -1L),
                STATE_TICKED_IDS to current?.ticked?.keys?.take(MAX_SAVED_IDS)?.toLongArray(),
                STATE_REVIEW_UNTICKED_IDS to current?.reviewUnticked?.take(MAX_SAVED_IDS)?.toLongArray()
            )
        }
        val folder: String? = savedState[FOLDER_KEY]
        val order = SortOrder.valueOf(savedState[ORDER_KEY] ?: SortOrder.NEWEST_FIRST.name)
        viewModelScope.launch {
            mutableSession.value = withContext(Dispatchers.IO) {
                val files = application.queryMediaFiles().orEmpty()
                    .filter { folder == null || it.folder == folder }
                    .sorted(order)
                val tickedIds = restored?.getLongArray(STATE_TICKED_IDS)?.toSet().orEmpty()
                val currentId = restored?.getLong(STATE_CURRENT_ID)
                val ticked = files.filter { it.id in tickedIds }.associateBy { it.id }
                ViewerSession(
                    files = files,
                    position = files.indexOfFirst { it.id == currentId }.coerceAtLeast(0),
                    ticked = ticked,
                    reviewUnticked = restored?.getLongArray(STATE_REVIEW_UNTICKED_IDS)?.toSet()
                        ?.intersect(ticked.keys)?.takeIf { ticked.isNotEmpty() }
                )
            }
        }
    }

    fun moveTo(position: Int) = mutableSession.update { it?.moveTo(position) }

    fun setCurrentTicked(isTicked: Boolean) = mutableSession.update { it?.setCurrentTicked(isTicked) }

    /** Opens the review screen, which shows the ticked files before they are deleted. */
    fun startReview() = mutableSession.update { it?.startReview() }

    fun toggleReviewed(id: Long) = mutableSession.update { it?.toggleReviewed(id) }

    fun closeReview(keepChanges: Boolean) = mutableSession.update { it?.closeReview(keepChanges) }

    /** Removes files that were deleted elsewhere. Files that were added since the start are not shown. */
    fun refresh() {
        viewModelScope.launch { removeMissingFiles() }
    }

    /** Starts deleting the files that are ticked on the review screen through system requests, see [nextRequest]. */
    fun startRequests(isTrash: Boolean) {
        val files = mutableSession.value?.reviewTicked.orEmpty()
        deletion = Deletion(files.ids(), isTrash, ArrayDeque(files.chunked(MAX_FILES_PER_REQUEST)))
    }

    /** The files of the next system request, or null if there are no more. */
    fun nextRequest(): List<MediaFile>? = deletion?.requests?.removeFirstOrNull()

    /** Updates the session after the last request, or after the user declined one. */
    fun finishRequests(isDeclined: Boolean) {
        viewModelScope.launch { finishDeletion(isDeclined) }
    }

    /** Deletes the files that are ticked on the review screen. */
    fun deleteDirectly() {
        val files = mutableSession.value?.reviewTicked.orEmpty()
        deletion = Deletion(files.ids(), isTrash = false, ArrayDeque())
        viewModelScope.launch {
            withContext(Dispatchers.IO) { getApplication<Application>().deleteDirectly(files) }
            finishDeletion(isDeclined = false)
        }
    }

    fun onDeletionResultShown() {
        mutableDeletionResult.value = null
    }

    private fun List<MediaFile>.ids(): Set<Long> = mapTo(HashSet()) { it.id }

    private suspend fun finishDeletion(isDeclined: Boolean) {
        val existingIds = removeMissingFiles()
        val finished = deletion ?: return
        deletion = null
        if (existingIds == null) {
            return
        }
        val remainingCount = finished.ids.count { it in existingIds }
        val result = DeletionResult(
            removedCount = finished.ids.size - remainingCount,
            // files the user declined to delete didn't fail
            failedCount = if (isDeclined) 0 else remainingCount,
            isTrash = finished.isTrash
        )
        if (result.removedCount > 0 || result.failedCount > 0) {
            mutableDeletionResult.value = result
        }
    }

    // Returns the ids of all existing files, or null if the system couldn't list them
    private suspend fun removeMissingFiles(): Set<Long>? {
        val existingIds = withContext(Dispatchers.IO) {
            getApplication<Application>().queryMediaFiles()?.mapTo(HashSet()) { it.id }
        } ?: return null
        mutableSession.update { it?.keepOnly(existingIds) }
        return existingIds
    }
}
