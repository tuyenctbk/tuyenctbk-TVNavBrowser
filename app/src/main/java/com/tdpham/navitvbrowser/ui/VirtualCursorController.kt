package com.tdpham.navitvbrowser.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.SystemClock
import android.view.Choreographer
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.webkit.WebView

/**
 * D-pad driven virtual cursor for browsing when a physical mouse is not available.
 * Features buttery smooth lerp interpolation for a modern UI/UX feel.
 */
class VirtualCursorController(
    private val container: View,
    private val cursor: ImageView,
    private val webView: WebView,
    private val speed: Float = 38f
) {
    var isEnabled: Boolean = false
        private set

    var onCursorActivity: (() -> Unit)? = null
    var onExitUp: (() -> Unit)? = null

    private var pulseAnimator: ObjectAnimator? = null
    
    // Smooth interpolation targets
    private var targetX = 0f
    private var targetY = 0f
    
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isEnabled) return
            
            // Lerp towards target
            val currentX = cursor.x
            val currentY = cursor.y
            
            val diffX = targetX - currentX
            val diffY = targetY - currentY
            
            if (Math.abs(diffX) > 0.5f || Math.abs(diffY) > 0.5f) {
                cursor.x = currentX + diffX * 0.35f
                cursor.y = currentY + diffY * 0.35f
                
                // Edge Scrolling
                val maxY = (container.height - cursor.height).coerceAtLeast(0).toFloat()
                if (cursor.y <= 0f && diffY < -1f) {
                    if (webView.canScrollVertically(-1)) {
                        webView.scrollBy(0, (diffY).toInt())
                    } else if (currentY <= 5f) {
                        onExitUp?.invoke()
                    }
                } else if (cursor.y >= maxY - 5f && diffY > 1f) {
                    webView.scrollBy(0, (diffY).toInt())
                }
            } else {
                cursor.x = targetX
                cursor.y = targetY
            }
            
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (isEnabled == enabled) return
        isEnabled = enabled
        if (enabled) {
            cursor.visibility = View.VISIBLE
            centerCursor()
            startPulse()
            webView.requestFocus()
            Choreographer.getInstance().postFrameCallback(frameCallback)
        } else {
            cursor.visibility = View.GONE
            stopPulse()
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
    }

    fun handleKey(event: KeyEvent): Boolean {
        if (!isEnabled) return false
        
        val keyCode = event.keyCode
        val repeatCount = event.repeatCount
        
        // Acceleration: ramp up speed by 25% per repeat, capping at 4.0x
        val accel = (1f + (repeatCount * 0.25f)).coerceAtMost(4.0f)
        val currentSpeed = speed * accel

        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                move(0f, -currentSpeed)
                true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                move(0f, currentSpeed)
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                move(-currentSpeed, 0f)
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                move(currentSpeed, 0f)
                true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X -> {
                simulateClick()
                true
            }
            KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                webView.pageUp(false)
                true
            }
            KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                webView.pageDown(false)
                true
            }
            else -> false
        }
    }

    fun hideForPhysicalPointer() {
        if (isEnabled) {
            cursor.visibility = View.GONE
        }
    }

    fun showIfEnabled() {
        if (isEnabled) {
            cursor.visibility = View.VISIBLE
        }
    }

    fun simulateClick() {
        // Use actual visually interpolated position for the click
        val x = cursor.x + cursor.width / 2f
        val y = cursor.y + cursor.height / 2f
        val downTime = SystemClock.uptimeMillis()

        val wasVisible = cursor.visibility == View.VISIBLE
        if (wasVisible) {
            cursor.visibility = View.INVISIBLE
        }

        val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
        val upEvent = MotionEvent.obtain(downTime, downTime + 50, MotionEvent.ACTION_UP, x, y, 0)

        container.dispatchTouchEvent(downEvent)
        container.dispatchTouchEvent(upEvent)

        downEvent.recycle()
        upEvent.recycle()

        if (wasVisible) {
            cursor.visibility = View.VISIBLE
        }

        cursor.animate().scaleX(0.75f).scaleY(0.75f).setDuration(60).withEndAction {
            cursor.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }.start()

        onCursorActivity?.invoke()
    }

    fun move(dx: Float, dy: Float) {
        val maxX = (container.width - cursor.width).coerceAtLeast(0).toFloat()
        val maxY = (container.height - cursor.height).coerceAtLeast(0).toFloat()
        
        targetX = (targetX + dx).coerceIn(0f, maxX)
        targetY = (targetY + dy).coerceIn(0f, maxY)

        onCursorActivity?.invoke()
    }

    private fun centerCursor() {
        container.post {
            if (container.width == 0 || container.height == 0) return@post
            targetX = container.width / 2f - cursor.width / 2f
            targetY = container.height / 2f - cursor.height / 2f
            cursor.x = targetX
            cursor.y = targetY
        }
    }

    private fun startPulse() {
        stopPulse()
        pulseAnimator = ObjectAnimator.ofFloat(cursor, View.ALPHA, 1f, 0.5f).apply {
            duration = 800
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun stopPulse() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        cursor.alpha = 1f
    }
}
