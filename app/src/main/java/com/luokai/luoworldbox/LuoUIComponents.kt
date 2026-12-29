package com.luokai.luoworldbox

import android.content.Context
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/**
 * Reusable native UI building blocks for modal content and management screens.
 * Rendering tokens and interactive states are owned by LuoUITheme.
 */
object LuoUIComponents {
    fun verticalContent(context: Context, paddingDp: Int = LuoUITheme.Spacing.ModalInsetDp): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (paddingDp * context.resources.displayMetrics.density).toInt()
            setPadding(padding, padding / 2, padding, padding / 2)
            background = LuoUITheme.surface(context, LuoUITheme.ELEVATED, 12f)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

    fun label(context: Context, value: String, primary: Boolean = true, sizeSp: Float = LuoUITheme.Typography.BodySp): TextView =
        TextView(context).apply {
            text = value
            textSize = sizeSp
            LuoUITheme.styleText(this, primary)
            val d = context.resources.displayMetrics.density
            setPadding(0, (8f * d).toInt(), 0, (4f * d).toInt())
        }

    fun sliderBar(
        context: Context,
        max: Int,
        progress: Int,
        onChanged: (Int) -> Unit
    ): SeekBar = SeekBar(context).apply {
        this.max = max.coerceAtLeast(0)
        this.progress = progress.coerceIn(0, this.max)
        progressTintList = android.content.res.ColorStateList.valueOf(LuoUITheme.GOLD)
        thumbTintList = android.content.res.ColorStateList.valueOf(LuoUITheme.TEXT)
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                if (fromUser) onChanged(value)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    fun sliderRow(
        context: Context,
        title: String,
        max: Int,
        progress: Int,
        valueText: (Int) -> String = { it.toString() },
        onChanged: (Int) -> Unit
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val d = context.resources.displayMetrics.density
            setPadding(0, (4f * d).toInt(), 0, (6f * d).toInt())
        }
        val heading = label(context, "$title: ${valueText(progress)}")
        row.addView(heading)
        row.addView(sliderBar(context, max, progress) { value ->
            heading.text = "$title: ${valueText(value)}"
            onChanged(value)
        })
        return row
    }

    fun toggle(
        context: Context,
        title: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit
    ): Switch = Switch(context).apply {
        text = title
        isChecked = checked
        val d = context.resources.displayMetrics.density
        setPadding(0, (6f * d).toInt(), 0, (6f * d).toInt())
        setTextColor(LuoUITheme.TEXT)
        thumbTintList = android.content.res.ColorStateList.valueOf(LuoUITheme.TEXT)
        trackTintList = android.content.res.ColorStateList.valueOf(LuoUITheme.BORDER)
        setOnCheckedChangeListener { _, value -> onChanged(value) }
    }

    fun actionButton(
        context: Context,
        title: String,
        selected: Boolean = false,
        destructive: Boolean = false,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = title
        LuoUITheme.styleButton(this, context, selected, destructive)
        setOnClickListener { onClick() }
    }

    fun scrollable(context: Context, content: android.view.View): ScrollView =
        ScrollView(context).apply {
            isFillViewport = true
            clipToPadding = false
            addView(content)
        }
}
