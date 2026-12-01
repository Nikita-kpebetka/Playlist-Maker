package com.practicum.playlistmaker.player.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.annotation.AttrRes
import androidx.annotation.StyleRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.toRect
import com.practicum.playlistmaker.R

class PlaybackButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    @AttrRes defStyleAttr: Int = 0,
    @StyleRes defStyleRes: Int = 0
) : View(context, attrs, defStyleAttr, defStyleRes) {

    private val playDrawable: Drawable?
    private val pauseDrawable: Drawable?
    private val imageRect = RectF()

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

                playDrawable = if (playResId != 0) {
                    ContextCompat.getDrawable(context, playResId)?.mutate()
                } else null

                pauseDrawable = if (pauseResId != 0) {
                    ContextCompat.getDrawable(context, pauseResId)?.mutate()
                } else null

                if (hasValue(R.styleable.PlaybackButtonView_iconTint)) {
                    val tintColor = getColor(R.styleable.PlaybackButtonView_iconTint, 0)
                    playDrawable?.setTint(tintColor)
                    pauseDrawable?.setTint(tintColor)
                }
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
        val bounds = imageRect.toRect()
        playDrawable?.bounds = bounds
        pauseDrawable?.bounds = bounds
    }

    override fun onDraw(canvas: Canvas) {
        val currentDrawable = if (isPlaying) pauseDrawable else playDrawable
        currentDrawable?.draw(canvas)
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