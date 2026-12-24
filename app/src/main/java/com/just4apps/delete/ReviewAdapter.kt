package com.just4apps.delete

import android.annotation.SuppressLint
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target

class ReviewAdapter(
    private val columns: Int,
    private val onFileClicked: (MediaFile) -> Unit
) : RecyclerView.Adapter<ReviewAdapter.Tile>() {
    companion object {
        private const val MAX_HEIGHT_RATIO = 3
    }

    private var files: List<MediaFile> = emptyList()
    private var untickedIds: Set<Long> = emptySet()

    @SuppressLint("NotifyDataSetChanged")
    fun show(newFiles: List<MediaFile>, newUntickedIds: Set<Long>) {
        val changedIds = (untickedIds - newUntickedIds) + (newUntickedIds - untickedIds)
        untickedIds = newUntickedIds
        if (files != newFiles) {
            files = newFiles
            notifyDataSetChanged()
        } else if (changedIds.isNotEmpty()) {
            files.forEachIndexed { position, file ->
                if (file.id in changedIds) {
                    // the payload keeps the image, only the tick changes
                    notifyItemChanged(position, Unit)
                }
            }
        }
    }

    override fun getItemCount() = files.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Tile {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_review, parent, false)
        return Tile(view, width = (parent.width - parent.paddingLeft - parent.paddingRight) / columns)
    }

    override fun onBindViewHolder(holder: Tile, position: Int) {
        val file = files[position]
        // without a height, all the tiles would fit on the screen and load at once
        holder.itemView.minimumHeight = holder.width
        Glide.with(holder.itemView)
            .load(file.uri)
            // as wide as the tile, also for very tall images
            .override(holder.width, holder.width * MAX_HEIGHT_RATIO)
            .fitCenter()
            .error(android.R.drawable.ic_menu_report_image)
            .listener(object : RequestListener<Drawable> {
                override fun onLoadFailed(
                    e: GlideException?, model: Any?, target: Target<Drawable>, isFirstResource: Boolean
                ) = false

                override fun onResourceReady(
                    resource: Drawable, model: Any, target: Target<Drawable>?,
                    dataSource: DataSource, isFirstResource: Boolean
                ): Boolean {
                    // from now on the image sets the height
                    holder.itemView.minimumHeight = 0
                    return false
                }
            })
            .into(holder.image)
        holder.playIcon.isVisible = file.isVideo
        holder.itemView.contentDescription = file.name
        holder.itemView.setOnClickListener { onFileClicked(file) }
        holder.showTicked(file.id !in untickedIds)
    }

    override fun onBindViewHolder(holder: Tile, position: Int, payloads: List<Any>) {
        if (payloads.isEmpty()) {
            onBindViewHolder(holder, position)
        } else {
            holder.showTicked(files[position].id !in untickedIds)
        }
    }

    override fun onViewRecycled(holder: Tile) = Glide.with(holder.itemView).clear(holder.image)

    class Tile(view: View, val width: Int) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.tileImage)
        val playIcon: View = view.findViewById(R.id.tilePlayIcon)
        private val overlay: View = view.findViewById(R.id.tileOverlay)
        private val tick: View = view.findViewById(R.id.tileTick)

        fun showTicked(isTicked: Boolean) {
            overlay.isVisible = isTicked
            tick.isVisible = isTicked
            // read out by screen readers
            itemView.isSelected = isTicked
        }
    }
}
