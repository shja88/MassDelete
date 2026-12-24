package com.just4apps.delete

import android.annotation.SuppressLint
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition

class MediaPagerAdapter(
    private val onPageAttached: () -> Unit,
    private val onMuteClicked: () -> Unit
) : RecyclerView.Adapter<MediaPagerAdapter.Page>() {

    var files: List<MediaFile> = emptyList()
        private set

    init {
        // pages of files that stay in the list are kept as they are
        setHasStableIds(true)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun show(newFiles: List<MediaFile>) {
        files = newFiles
        notifyDataSetChanged()
    }

    override fun getItemCount() = files.size

    override fun getItemId(position: Int) = files[position].id

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Page {
        val page = Page(LayoutInflater.from(parent.context).inflate(R.layout.item_page, parent, false))
        page.muteButton.setOnClickListener { onMuteClicked() }
        return page
    }

    override fun onBindViewHolder(holder: Page, position: Int) = holder.bind(files[position])

    override fun onViewRecycled(holder: Page) = holder.clear()

    override fun onViewAttachedToWindow(holder: Page) = onPageAttached()

    class Page(view: View) : RecyclerView.ViewHolder(view) {
        companion object {
            // enough to judge details, without using too much memory
            private const val ZOOMED_IMAGE_SIZE = 4096
        }

        val playerView: PlayerView = view.findViewById(R.id.video)
        val muteButton: ImageButton = view.findViewById(R.id.btnMute)
        private val imageView: ZoomImageView = view.findViewById(R.id.image)
        private val errorText: View = view.findViewById(R.id.errorText)
        private val glide = Glide.with(view)
        private var zoomedImage: Target<Drawable>? = null
        var file: MediaFile? = null
            private set

        fun bind(newFile: MediaFile) {
            if (newFile == file) {
                return
            }
            clear()
            file = newFile
            errorText.isVisible = false
            playerView.isVisible = newFile.isVideo
            muteButton.isVisible = newFile.isVideo
            imageView.contentDescription = newFile.name
            imageView.isZoomEnabled = !newFile.isVideo
            imageView.onZoomStarted = { loadZoomedImage(newFile) }
            glide.load(newFile.uri)
                .downsample(DownsampleStrategy.CENTER_INSIDE)
                .listener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: GlideException?, model: Any?, target: Target<Drawable>, isFirstResource: Boolean
                    ): Boolean {
                        // a video may play even if it has no still frame
                        errorText.isVisible = !newFile.isVideo
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable, model: Any, target: Target<Drawable>?,
                        dataSource: DataSource, isFirstResource: Boolean
                    ) = false
                })
                .into(imageView as ImageView)
        }

        fun clear() {
            file = null
            playerView.player = null
            clearZoomedImage()
            glide.clear(imageView)
            imageView.resetZoom()
        }

        fun showMuted(isMuted: Boolean) {
            muteButton.setImageResource(if (isMuted) R.drawable.volume_off else R.drawable.volume_on)
            muteButton.contentDescription =
                itemView.context.getString(if (isMuted) R.string.unmute else R.string.mute)
        }

        fun showVideoError() {
            errorText.isVisible = true
            playerView.isVisible = false
            muteButton.isVisible = false
        }

        fun resetZoom() = imageView.resetZoom()

        private fun loadZoomedImage(file: MediaFile) {
            if (zoomedImage != null) {
                return
            }
            zoomedImage = glide.load(file.uri)
                .downsample(DownsampleStrategy.CENTER_INSIDE)
                .into(object : CustomTarget<Drawable>(ZOOMED_IMAGE_SIZE, ZOOMED_IMAGE_SIZE) {
                    override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                        // animations keep playing in the first version
                        if (resource !is android.graphics.drawable.Animatable) {
                            imageView.setImageDrawable(resource)
                        }
                    }

                    override fun onLoadCleared(placeholder: Drawable?) = imageView.setImageDrawable(null)
                })
        }

        private fun clearZoomedImage() {
            zoomedImage?.let { glide.clear(it) }
            zoomedImage = null
        }
    }
}
