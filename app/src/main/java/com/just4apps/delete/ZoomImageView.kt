package com.just4apps.delete

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.max
import kotlin.math.min

/** Fits its image to the view. Pinch or double-tap to zoom, then drag to move around. */
class ZoomImageView(context: Context, attrs: AttributeSet?) : AppCompatImageView(context, attrs) {
    companion object {
        private const val MAX_ZOOM = 8f
        private const val DOUBLE_TAP_ZOOM = 3f
    }

    var isZoomEnabled = true
    /** Called when the user starts zooming in, for example to load a sharper image. */
    var onZoomStarted: (() -> Unit)? = null

    // 1 fits the image to the view
    var zoom = 1f
        private set
    // the distance of the image's center from the view's center
    private var offsetX = 0f
    private var offsetY = 0f

    private val scaleDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                zoomTo(zoom * detector.scaleFactor, detector.focusX, detector.focusY)
                return true
            }
        })
    private val gestureDetector = GestureDetector(context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true

            override fun onDoubleTap(e: MotionEvent): Boolean {
                zoomTo(if (zoom > 1f) 1f else DOUBLE_TAP_ZOOM, e.x, e.y)
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                offsetX -= distanceX
                offsetY -= distanceY
                updateMatrix()
                return true
            }
        })

    init {
        scaleType = ScaleType.MATRIX
    }

    fun resetZoom() {
        zoom = 1f
        offsetX = 0f
        offsetY = 0f
        updateMatrix()
    }

    // a sharper version of the same image keeps the zoom
    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        updateMatrix()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateMatrix()
    }

    // zooming is a visual aid, there is no click action to expose
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isZoomEnabled || drawable == null) {
            return super.onTouchEvent(event)
        }
        // otherwise the pager would take the gesture and switch to another file
        if (event.pointerCount > 1 || zoom > 1f) {
            parent.requestDisallowInterceptTouchEvent(true)
        }
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        return true
    }

    private fun zoomTo(newZoom: Float, focusX: Float, focusY: Float) {
        val oldZoom = zoom
        zoom = newZoom.coerceIn(1f, MAX_ZOOM)
        // keep the point under the fingers in place
        val focusFromCenterX = focusX - width / 2f
        val focusFromCenterY = focusY - height / 2f
        offsetX = focusFromCenterX - (focusFromCenterX - offsetX) * zoom / oldZoom
        offsetY = focusFromCenterY - (focusFromCenterY - offsetY) * zoom / oldZoom
        updateMatrix()
        if (oldZoom == 1f && zoom > 1f) {
            onZoomStarted?.invoke()
        }
    }

    private fun updateMatrix() {
        val imageWidth = drawable?.intrinsicWidth ?: return
        val imageHeight = drawable?.intrinsicHeight ?: return
        if (imageWidth <= 0 || imageHeight <= 0 || width == 0 || height == 0) {
            return
        }
        val scale = min(width / imageWidth.toFloat(), height / imageHeight.toFloat()) * zoom
        // don't let the image leave the view
        val maxOffsetX = max(0f, (imageWidth * scale - width) / 2)
        val maxOffsetY = max(0f, (imageHeight * scale - height) / 2)
        offsetX = offsetX.coerceIn(-maxOffsetX, maxOffsetX)
        offsetY = offsetY.coerceIn(-maxOffsetY, maxOffsetY)
        imageMatrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(
                (width - imageWidth * scale) / 2 + offsetX,
                (height - imageHeight * scale) / 2 + offsetY
            )
        }
    }
}
