package com.luokai.luoworldbox

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/**
 * Shared visual language for every native dialog and programmatic menu surface.
 * Keep these tokens aligned with GameView's Canvas palette.
 */
object LuoUITheme {
    const val PANEL = 0xFF14171C.toInt()
    const val ELEVATED = 0xFF1C2027.toInt()
    const val SECONDARY = 0xFF252A32.toInt()
    const val TEXT = 0xFFF0F1F4.toInt()
    const val MUTED = 0xFFA3AAB4.toInt()
    const val GOLD = 0xFFC6A66B.toInt()
    const val BORDER = 0xFF555E69.toInt()
    const val DANGER = 0xFFD66B68.toInt()
    const val SUCCESS = 0xFF80B99A.toInt()

    fun surface(context: Context, color: Int = PANEL, radiusDp: Float = 14f): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * context.resources.displayMetrics.density
            setStroke(context.resources.displayMetrics.density.toInt().coerceAtLeast(1), BORDER)
        }

    fun interactiveSurface(
        context: Context,
        color: Int = ELEVATED,
        radiusDp: Float = 10f
    ): StateListDrawable = StateListDrawable().apply {
        addState(intArrayOf(-android.R.attr.state_enabled), surface(context, PANEL, radiusDp))
        addState(intArrayOf(android.R.attr.state_pressed), surface(context, SECONDARY, radiusDp))
        addState(intArrayOf(android.R.attr.state_focused), surface(context, SECONDARY, radiusDp))
        addState(intArrayOf(), surface(context, color, radiusDp))
    }

    fun applyDialog(dialog: AlertDialog, context: Context) {
        val density = context.resources.displayMetrics.density
        dialog.window?.let { window ->
            window.setBackgroundDrawable(surface(context, PANEL, 16f))
            window.setDimAmount(0.58f)
            val availableWidth = (context.resources.displayMetrics.widthPixels - 32f * density).toInt()
            val professionalMaxWidth = (620f * density).toInt()
            val width = minOf(availableWidth, professionalMaxWidth).coerceAtLeast(1)
            window.setLayout(width, android.view.WindowManager.LayoutParams.WRAP_CONTENT)
        }
        dialog.window?.decorView?.let { styleDialogTree(it, context) }
        val titleId = context.resources.getIdentifier("alertTitle", "id", "android")
        if (titleId != 0) dialog.findViewById<TextView>(titleId)?.apply {
            setTextColor(TEXT)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = 19f
        }
        dialog.findViewById< TextView >(android.R.id.message)?.apply {
            setTextColor(MUTED)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = 15f
            setLineSpacing(2f * density, 1.05f)
        }
        for (which in intArrayOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)) {
            dialog.getButton(which)?.apply {
                setTextColor(if (which == AlertDialog.BUTTON_POSITIVE) GOLD else MUTED)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                isAllCaps = false
                minHeight = (48f * density).toInt()
                background = interactiveSurface(context, SECONDARY, 10f)
                stateListAnimator = null
            }
        }
    }

    private fun styleDialogTree(view: View, context: Context) {
        val density = context.resources.displayMetrics.density
        when (view) {
            is EditText -> {
                view.setTextColor(TEXT)
                view.setHintTextColor(MUTED)
                view.textSize = 15f
                view.background = surface(context, SECONDARY, 9f)
                view.setPadding((12f * density).toInt(), (9f * density).toInt(),
                    (12f * density).toInt(), (9f * density).toInt())
            }
            is Switch -> {
                view.setTextColor(TEXT)
                view.textSize = 14f
                view.thumbTintList = ColorStateList.valueOf(TEXT)
                view.trackTintList = ColorStateList.valueOf(BORDER)
                view.minHeight = (48f * density).toInt()
            }
            is CompoundButton -> {
                view.setTextColor(TEXT)
                view.textSize = 14f
                view.buttonTintList = ColorStateList.valueOf(GOLD)
                view.minHeight = (48f * density).toInt()
            }
            is SeekBar -> {
                view.progressTintList = ColorStateList.valueOf(GOLD)
                view.thumbTintList = ColorStateList.valueOf(TEXT)
            }
            is Button -> {
                view.setTextColor(TEXT)
                view.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                view.isAllCaps = false
                view.minHeight = (48f * density).toInt()
                view.background = interactiveSurface(context, ELEVATED, 10f)
                view.stateListAnimator = null
            }
            is TextView -> {
                view.setTextColor(TEXT)
                view.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                view.textSize = 14f
            }
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) styleDialogTree(view.getChildAt(index), context)
        }
    }

    fun styleText(view: TextView, primary: Boolean = true) {
        view.setTextColor(if (primary) TEXT else MUTED)
        view.typeface = Typeface.create(if (primary) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
    }

    fun styleButton(view: Button, context: Context, selected: Boolean = false, destructive: Boolean = false) {
        view.setTextColor(if (destructive) DANGER else if (selected) GOLD else TEXT)
        view.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        view.isAllCaps = false
        view.minHeight = (48f * context.resources.displayMetrics.density).toInt()
        view.background = interactiveSurface(context, if (selected) SECONDARY else ELEVATED, 10f)
        view.stateListAnimator = null
    }
}
