package com.practicum.playlistmaker.player.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.annotation.AttrRes
import androidx.annotation.StyleRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.practicum.playlistmaker.R

class PlaybackButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    @AttrRes defStyleAttr: Int = 0,
    @StyleRes defStyleRes: Int = 0
) : View(context, attrs, defStyleAttr, defStyleRes) {

    private val playBitmap: Bitmap?
    private val pauseBitmap: Bitmap?
    private val imageRect = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    var isPlaying: Boolean = false
        private set

    init {
        context.theme.obtainStyledAttributes(
            attrs,
            R.styleable.PlaybackButtonView,
            defStyleAttr,
            defStyleRes
        ).apply {
            try {
                val playResId = getResourceId(R.styleable.PlaybackButtonView_playIconResId, 0)
                val pauseResId = getResourceId(R.styleable.PlaybackButtonView_pauseIconResId, 0)

                if (hasValue(R.styleable.PlaybackButtonView_iconTint)) {
                    val tintColor = getColor(R.styleable.PlaybackButtonView_iconTint, 0)
                    paint.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
                }

                playBitmap = if (playResId != 0) {
                    ContextCompat.getDrawable(context, playResId)?.toBitmap()
                } else null

                pauseBitmap = if (pauseResId != 0) {
                    ContextCompat.getDrawable(context, pauseResId)?.toBitmap()
                } else null
            } finally {
                recycle()
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        imageRect.set(
            paddingLeft.toFloat(),
            paddingTop.toFloat(),
            (w - paddingRight).toFloat(),
            (h - paddingBottom).toFloat()
        )
    }

    override fun onDraw(canvas: Canvas) {
        val currentBitmap = if (isPlaying) pauseBitmap else playBitmap
        currentBitmap?.let {
            canvas.drawBitmap(it, null, imageRect, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                return true
            }
            MotionEvent.ACTION_UP -> {
                val isInside = event.x in 0f..width.toFloat() && event.y in 0f..height.toFloat()
                if (isInside && isEnabled) {
                    toggleState()
                    performClick()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun setPlayingState(playing: Boolean) {
        if (isPlaying != playing) {
            isPlaying = playing
            invalidate()
        }
    }

    private fun toggleState() {
        isPlaying = !isPlaying
        invalidate()
    }
}