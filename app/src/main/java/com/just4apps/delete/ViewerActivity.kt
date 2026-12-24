package com.just4apps.delete

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.text.format.Formatter
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlinx.coroutines.launch

/** Shows the files one by one, and deletes the ones the user ticked. */
class ViewerActivity : AppCompatActivity() {
    companion object {
        fun intent(context: Context, folder: String?, order: SortOrder): Intent =
            Intent(context, ViewerActivity::class.java)
                .putExtra(ViewerViewModel.FOLDER_KEY, folder)
                .putExtra(ViewerViewModel.ORDER_KEY, order.name)
    }

    private val viewModel: ViewerViewModel by viewModels()
    private lateinit var pager: ViewPager2
    private lateinit var btnDelete: Button
    private lateinit var tickBox: CheckBox
    private lateinit var reviewScreen: ReviewScreen
    private val pagerAdapter = MediaPagerAdapter(
        // the page can be looked up only after the layout is done
        onPageAttached = { pager.post { updatePlayer() } },
        onMuteClicked = { setMuted(player?.volume != 0f) }
    )
    private var player: ExoPlayer? = null
    // the page that shows the player, and its video
    private var playingPage: MediaPagerAdapter.Page? = null
    private var playingFile: MediaFile? = null
    private var isResumed = false
    private val requestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (result.resultCode == Activity.RESULT_OK) {
                launchNextRequest()
            } else {
                viewModel.finishRequests(isDeclined = true)
            }
        }
    }
    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (viewModel.session.value?.isReviewing == true) leaveReview() else showExitDialog()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(barStyle, barStyle)
        setContentView(R.layout.activity_viewer)
        findViewById<View>(R.id.viewerRoot).addSafeInsetsToPadding()

        pager = findViewById(R.id.pager)
        btnDelete = findViewById(R.id.btnDelete)
        tickBox = findViewById(R.id.tickBox)

        // the view model keeps the position
        pager.isSaveEnabled = false
        pager.offscreenPageLimit = 1
        pager.adapter = pagerAdapter
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                viewModel.moveTo(position)
                updatePlayer()
            }

            override fun onPageScrollStateChanged(state: Int) {
                if (state == ViewPager2.SCROLL_STATE_IDLE) {
                    pageAt(pager.currentItem - 1)?.resetZoom()
                    pageAt(pager.currentItem + 1)?.resetZoom()
                }
            }
        })

        findViewById<View>(R.id.btnPrevious).setOnClickListener { pager.currentItem -= 1 }
        findViewById<View>(R.id.btnNext).setOnClickListener { pager.currentItem += 1 }
        tickBox.setOnClickListener {
            viewModel.setCurrentTicked(tickBox.isChecked)
            if (tickBox.isChecked && viewModel.session.value?.hasNext == true) {
                pager.currentItem += 1
            }
        }
        reviewScreen = ReviewScreen(
            root = findViewById(R.id.reviewPanel),
            onFileClicked = { viewModel.toggleReviewed(it.id) },
            onDeleteClicked = { deleteReviewed() }
        )
        btnDelete.setOnClickListener {
            reviewScreen.resetTrashChoice()
            viewModel.startReview()
        }
        onBackPressedDispatcher.addCallback(this, backCallback)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.session.collect { if (it != null) show(it) } }
                launch { viewModel.deletionResult.collect { if (it != null) showDeletionResult(it) } }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        player = ExoPlayer.Builder(this).build().also { it.addListener(PlayerListener()) }
    }

    override fun onResume() {
        super.onResume()
        if (!hasMediaAccess()) {
            // the start screen asks for it
            finish()
            return
        }
        isResumed = true
        viewModel.refresh()
        updatePlayer()
        player?.play()
    }

    override fun onPause() {
        super.onPause()
        isResumed = false
        player?.pause()
    }

    override fun onStop() {
        super.onStop()
        stopVideo()
        player?.release()
        player = null
    }

    private fun show(session: ViewerSession) {
        val file = session.current
        findViewById<View>(R.id.loading).isVisible = false
        findViewById<View>(R.id.emptyText).isVisible = file == null
        findViewById<View>(R.id.filePanel).isInvisible = file == null
        findViewById<View>(R.id.positionText).isInvisible = file == null

        if (pagerAdapter.files !== session.files) {
            pagerAdapter.show(session.files)
        }
        if (file != null && pager.currentItem != session.position) {
            pager.setCurrentItem(session.position, false)
        }

        btnDelete.isEnabled = session.ticked.isNotEmpty()
        // the review screen is only open while there are ticked files
        backCallback.isEnabled = session.ticked.isNotEmpty()
        showReview(session)
        findViewById<TextView>(R.id.tickedText).text = if (session.ticked.isEmpty()) "" else getString(
            R.string.ticked, session.ticked.size, Formatter.formatShortFileSize(this, session.tickedBytes)
        )
        if (file == null) {
            stopVideo()
            return
        }
        findViewById<TextView>(R.id.positionText).text =
            getString(R.string.position, session.position + 1, session.files.size)
        findViewById<TextView>(R.id.nameText).text = file.name
        findViewById<TextView>(R.id.folderText).text = folderLabel(file.folder)
        findViewById<TextView>(R.id.dateSizeText).text = getString(
            R.string.date_and_size,
            DateUtils.formatDateTime(
                this, file.dateMs,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or
                    DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH
            ),
            Formatter.formatShortFileSize(this, file.sizeBytes)
        )
        tickBox.isChecked = session.isCurrentTicked
        findViewById<View>(R.id.btnPrevious).isEnabled = session.hasPrevious
        findViewById<View>(R.id.btnNext).isEnabled = session.hasNext
    }

    // region Deleting

    private fun showReview(session: ViewerSession) {
        val viewerPanel = findViewById<View>(R.id.viewerPanel)
        val wasReviewing = viewerPanel.isInvisible
        // invisible and not gone, so the pager keeps its place
        viewerPanel.isInvisible = session.isReviewing
        reviewScreen.show(session)
        if (wasReviewing != session.isReviewing) {
            updatePlayer()
        }
    }

    private fun leaveReview() {
        val untickedCount = viewModel.session.value?.reviewUnticked?.size ?: 0
        if (untickedCount == 0) {
            viewModel.closeReview(keepChanges = false)
            return
        }
        AlertDialog.Builder(this)
            .setMessage(resources.getQuantityString(R.plurals.keep_unticked_question, untickedCount, untickedCount))
            .setPositiveButton(R.string.yes) { _, _ -> viewModel.closeReview(keepChanges = true) }
            .setNegativeButton(R.string.no) { _, _ -> viewModel.closeReview(keepChanges = false) }
            .show()
    }

    private fun deleteReviewed() {
        val count = viewModel.session.value?.reviewTicked?.size ?: 0
        if (count == 0 || viewModel.isDeleting) {
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // the system asks for confirmation
            viewModel.startRequests(isTrash = reviewScreen.isTrashChosen)
            launchNextRequest()
            return
        }
        AlertDialog.Builder(this)
            .setMessage(resources.getQuantityString(R.plurals.delete_question, count, count))
            .setPositiveButton(R.string.yes) { _, _ -> viewModel.deleteDirectly() }
            .setNegativeButton(R.string.no, null)
            .show()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun launchNextRequest() {
        val files = viewModel.nextRequest()
        if (files == null) {
            viewModel.finishRequests(isDeclined = false)
            return
        }
        val request = createRemoveRequest(files, viewModel.isMovingToTrash)
        requestLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }

    private fun showDeletionResult(result: DeletionResult) {
        val messages = mutableListOf<String>()
        if (result.removedCount > 0) {
            messages += resources.getQuantityString(
                if (result.isTrash) R.plurals.trashed else R.plurals.deleted,
                result.removedCount, result.removedCount
            )
        }
        if (result.failedCount > 0) {
            messages += resources.getQuantityString(R.plurals.not_deleted, result.failedCount, result.failedCount)
        }
        Toast.makeText(this, messages.joinToString("\n"), Toast.LENGTH_LONG).show()
        viewModel.onDeletionResultShown()
    }

    private fun showExitDialog() {
        val count = viewModel.session.value?.ticked?.size ?: 0
        AlertDialog.Builder(this)
            .setMessage(resources.getQuantityString(R.plurals.exit_question, count, count))
            .setPositiveButton(R.string.yes) { _, _ -> finish() }
            .setNegativeButton(R.string.no, null)
            .show()
    }

    // endregion

    // region Playing videos

    private fun pageAt(position: Int): MediaPagerAdapter.Page? =
        (pager.getChildAt(0) as RecyclerView).findViewHolderForAdapterPosition(position) as? MediaPagerAdapter.Page

    /** Plays the current file if it's a video, and stops the previous one. */
    private fun updatePlayer() {
        val player = player ?: return
        val session = viewModel.session.value
        if (session?.isReviewing == true) {
            stopVideo()
            return
        }
        val file = session?.current
        val page = pageAt(pager.currentItem)?.takeIf { it.file == file }
        if (file == null || !file.isVideo || page == null || !isResumed) {
            if (file != playingFile) {
                stopVideo()
            }
            return
        }
        if (playingFile == file && playingPage == page && page.playerView.player == player) {
            return
        }
        stopVideo()
        playingFile = file
        playingPage = page
        page.playerView.player = player
        setMuted(true)
        player.setMediaItem(MediaItem.fromUri(file.uri))
        player.prepare()
        player.play()
    }

    private fun stopVideo() {
        playingPage?.playerView?.player = null
        playingPage = null
        playingFile = null
        player?.stop()
        player?.clearMediaItems()
    }

    private fun setMuted(isMuted: Boolean) {
        val player = player ?: return
        // a muted video doesn't interrupt music from other apps
        player.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            !isMuted
        )
        player.volume = if (isMuted) 0f else 1f
        playingPage?.showMuted(isMuted)
    }

    private inner class PlayerListener : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            pager.keepScreenOn = isPlaying
        }

        override fun onPlayerError(error: PlaybackException) {
            playingPage?.showVideoError()
        }
    }

    // endregion
}
