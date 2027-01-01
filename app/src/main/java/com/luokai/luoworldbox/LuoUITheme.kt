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
    const val PANEL = 0xFF17212A.toInt()
    const val ELEVATED = 0xFF202D37.toInt()
    const val SECONDARY = 0xFF2C3B46.toInt()
    const val TEXT = 0xFFF3F5F6.toInt()
    const val MUTED = 0xFFB5C0C7.toInt()
    const val GOLD = 0xFFE46A50.toInt()
    const val BORDER = 0xFF66747D.toInt()
    const val DANGER = 0xFFD66B68.toInt()
    const val SUCCESS = 0xFF80B99A.toInt()

    object Typography {
        const val ModalTitleSp = 19f
        const val BodySp = 14f
        const val InputSp = 15f
        const val CardTitleSp = 15f
        const val MetadataSp = 10f
        const val DescriptionSp = 12f
    }

    object Spacing {
        const val ModalInsetDp = 16
        const val CardPaddingDp = 13
        const val CardGapDp = 8
        const val TouchTargetDp = 48
        const val CardMinHeightDp = 68
    }

    object Shapes {
        const val PanelRadiusDp = 14f
        const val DialogRadiusDp = 16f
        const val CardRadiusDp = 10f
        const val InputRadiusDp = 9f
        const val ButtonRadiusDp = 10f
        const val MaxDialogWidthDp = 620f
    }

    object Shadows {
        const val DialogDimAmount = 0.58f
    }

    fun surface(context: Context, color: Int = PANEL, radiusDp: Float = Shapes.PanelRadiusDp): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * context.resources.displayMetrics.density
            setStroke(context.resources.displayMetrics.density.toInt().coerceAtLeast(1), BORDER)
        }

    fun interactiveSurface(
        context: Context,
        color: Int = ELEVATED,
        radiusDp: Float = Shapes.ButtonRadiusDp
    ): StateListDrawable = StateListDrawable().apply {
        addState(intArrayOf(-android.R.attr.state_enabled), surface(context, PANEL, radiusDp))
        addState(intArrayOf(android.R.attr.state_pressed), surface(context, SECONDARY, radiusDp))
        addState(intArrayOf(android.R.attr.state_focused), surface(context, SECONDARY, radiusDp))
        addState(intArrayOf(), surface(context, color, radiusDp))
    }

    fun applyDialog(dialog: AlertDialog, context: Context) {
        val density = context.resources.displayMetrics.density
        dialog.window?.let { window ->
            window.setBackgroundDrawable(surface(context, PANEL, Shapes.DialogRadiusDp))
            window.decorView.elevation = 16f * density
            window.setDimAmount(Shadows.DialogDimAmount)
            val availableWidth = (context.resources.displayMetrics.widthPixels - 32f * density).toInt()
            val professionalMaxWidth = (Shapes.MaxDialogWidthDp * density).toInt()
            val width = minOf(availableWidth, professionalMaxWidth).coerceAtLeast(1)
            window.setLayout(width, android.view.WindowManager.LayoutParams.WRAP_CONTENT)
        }
        dialog.window?.decorView?.let { styleDialogTree(it, context) }
        val titleId = context.resources.getIdentifier("alertTitle", "id", "android")
        if (titleId != 0) dialog.findViewById<TextView>(titleId)?.apply {
            setTextColor(TEXT)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = Typography.ModalTitleSp
        }
        dialog.findViewById< TextView >(android.R.id.message)?.apply {
            setTextColor(MUTED)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = Typography.BodySp
            setLineSpacing(2f * density, 1.05f)
        }
        for (which in intArrayOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)) {
            dialog.getButton(which)?.apply {
                setTextColor(if (which == AlertDialog.BUTTON_POSITIVE) GOLD else MUTED)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                isAllCaps = false
                minHeight = (Spacing.TouchTargetDp * density).toInt()
                background = interactiveSurface(context, SECONDARY, Shapes.ButtonRadiusDp)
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
                view.textSize = Typography.InputSp
                view.background = surface(context, SECONDARY, Shapes.InputRadiusDp)
                view.setPadding((12f * density).toInt(), (9f * density).toInt(),
                    (12f * density).toInt(), (9f * density).toInt())
            }
            is Switch -> {
                view.setTextColor(TEXT)
                view.textSize = Typography.BodySp
                view.thumbTintList = ColorStateList.valueOf(TEXT)
                view.trackTintList = ColorStateList.valueOf(BORDER)
                view.minHeight = (Spacing.TouchTargetDp * density).toInt()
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
                view.background = interactiveSurface(context, ELEVATED, Shapes.ButtonRadiusDp)
                view.stateListAnimator = null
            }
            is TextView -> {
                // Preserve the component's authored size and weight; only unify its color.
                view.setTextColor(TEXT)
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
        view.minHeight = (Spacing.TouchTargetDp * context.resources.displayMetrics.density).toInt()
        view.background = interactiveSurface(context, if (selected) SECONDARY else ELEVATED, Shapes.ButtonRadiusDp)
        view.stateListAnimator = null
    }
}
