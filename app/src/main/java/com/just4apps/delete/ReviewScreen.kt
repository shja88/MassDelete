package com.just4apps.delete

import android.os.Build
import android.text.format.Formatter
import android.view.View
import android.widget.CheckBox
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Shows the ticked files as tiles before they are deleted, so files that were ticked by mistake can be unticked. */
class ReviewScreen(
    private val root: View,
    onFileClicked: (MediaFile) -> Unit,
    onDeleteClicked: () -> Unit
) {
    companion object {
        private const val COLUMNS = 3
    }

    private val tileAdapter = ReviewAdapter(COLUMNS, onFileClicked)
    private val tileList: RecyclerView = root.findViewById(R.id.reviewList)
    private val countText: TextView = root.findViewById(R.id.reviewCountText)
    private val trashBox: CheckBox = root.findViewById(R.id.trashBox)
    private val btnDelete: View = root.findViewById(R.id.btnReviewDelete)

    /** Whether to move the files to the trash, which exists since Android 11. */
    val isTrashChosen: Boolean get() = trashBox.isVisible && trashBox.isChecked

    init {
        tileList.layoutManager = GridLayoutManager(root.context, COLUMNS)
        tileList.adapter = tileAdapter
        trashBox.isVisible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        btnDelete.setOnClickListener { onDeleteClicked() }
    }

    fun resetTrashChoice() {
        trashBox.isChecked = true
    }

    fun show(session: ViewerSession) {
        root.isVisible = session.isReviewing
        tileAdapter.show(session.reviewFiles, session.reviewUnticked.orEmpty())
        if (!session.isReviewing) {
            return
        }
        val ticked = session.reviewTicked
        countText.text = root.context.getString(
            R.string.ticked,
            ticked.size,
            Formatter.formatShortFileSize(root.context, ticked.sumOf { it.sizeBytes })
        )
        btnDelete.isEnabled = ticked.isNotEmpty()
    }
}
