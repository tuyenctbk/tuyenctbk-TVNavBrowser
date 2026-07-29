package com.tdpham.navitvbrowser.ui

import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.interpolator.view.animation.FastOutSlowInInterpolator

/**
 * Helper to apply Leanback-style TV focus scaling and elevation shadow effects to UI elements.
 */
object FocusAnimationHelper {

    private const val DEFAULT_FOCUSED_SCALE = 1.10f
    private const val ANIM_DURATION_MS = 180L
    private const val FOCUSED_TRANSLATION_Z_DP = 12f

    private val focusInterpolator = FastOutSlowInInterpolator()
    private val unfocusInterpolator = FastOutSlowInInterpolator()

    fun apply(
        view: View,
        focusedScale: Float = DEFAULT_FOCUSED_SCALE,
        additionalOnFocusChange: View.OnFocusChangeListener? = null
    ) {
        // Ensure parent containers do not clip scaled child view or shadow
        disableParentClipping(view)

        val initialTranslationZ = view.translationZ
        val focusedTranslationZ = view.resources.displayMetrics.density * FOCUSED_TRANSLATION_Z_DP

        val existingListener = view.onFocusChangeListener

        view.setOnFocusChangeListener { v, hasFocus ->
            existingListener?.onFocusChange(v, hasFocus)
            additionalOnFocusChange?.onFocusChange(v, hasFocus)

            val targetScale = if (hasFocus) focusedScale else 1f
            val targetTranslationZ = if (hasFocus) initialTranslationZ + focusedTranslationZ else initialTranslationZ
            val interpolator = if (hasFocus) focusInterpolator else unfocusInterpolator

            v.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .translationZ(targetTranslationZ)
                .setDuration(ANIM_DURATION_MS)
                .setInterpolator(interpolator)
                .start()
        }
    }

    fun applyAll(vararg views: View, focusedScale: Float = DEFAULT_FOCUSED_SCALE) {
        views.forEach { apply(it, focusedScale) }
    }

    private fun disableParentClipping(view: View) {
        var parent = view.parent
        var depth = 0
        while (parent is ViewGroup && depth < 3) {
            parent.clipChildren = false
            parent.clipToPadding = false
            parent = parent.parent
            depth++
        }
    }
}

