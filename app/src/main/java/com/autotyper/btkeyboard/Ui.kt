package com.autotyper.btkeyboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.LinearLayout
import android.widget.TextView

/** Small design toolkit built on framework drawables — no external libraries. */
object Ui {
    val BG = Color.parseColor("#0F1729")
    val SURFACE = Color.parseColor("#1E293B")
    val SURFACE2 = Color.parseColor("#243247")
    val BORDER = Color.parseColor("#334155")
    val TEXT = Color.parseColor("#F1F5F9")
    val MUTED = Color.parseColor("#94A3B8")

    val GREEN = Color.parseColor("#22C55E")
    val AMBER = Color.parseColor("#F59E0B")
    val RED = Color.parseColor("#EF4444")

    val TILES = intArrayOf(
        Color.parseColor("#6366F1"), // indigo
        Color.parseColor("#EC4899"), // pink
        Color.parseColor("#10B981"), // emerald
        Color.parseColor("#F59E0B"), // amber
        Color.parseColor("#3B82F6"), // blue
        Color.parseColor("#A855F7")  // purple
    )

    fun dp(ctx: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    fun rounded(color: Int, radiusPx: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radiusPx }

    fun roundedStroke(fill: Int, stroke: Int, strokeWidthPx: Int, radiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = radiusPx; setStroke(strokeWidthPx, stroke)
        }

    /** A darker shade of [color] for ripple feedback. */
    private fun darken(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).toInt()
        val g = (Color.green(color) * factor).toInt()
        val b = (Color.blue(color) * factor).toInt()
        return Color.argb(a, r, g, b)
    }

    fun rippleBg(fill: Int, radiusPx: Float): RippleDrawable {
        val content = rounded(fill, radiusPx)
        val mask = rounded(Color.WHITE, radiusPx)
        return RippleDrawable(ColorStateList.valueOf(darken(fill, 0.6f)), content, mask)
    }

    fun rippleStroke(fill: Int, stroke: Int, radiusPx: Float, ctx: Context): RippleDrawable {
        val content = roundedStroke(fill, stroke, dp(ctx, 1f), radiusPx)
        val mask = rounded(Color.WHITE, radiusPx)
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#33FFFFFF")), content, mask)
    }

    /** Big colored phrase tile. */
    fun tile(
        ctx: Context,
        label: String,
        color: Int,
        onClick: () -> Unit,
        onLongClick: () -> Unit
    ): TextView {
        val r = dp(ctx, 22f).toFloat()
        return TextView(ctx).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 21f
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 14f), dp(ctx, 14f), dp(ctx, 14f), dp(ctx, 14f))
            background = rippleBg(color, r)
            elevation = dp(ctx, 4f).toFloat()
            outlineProvider = ViewOutlineProvider.BACKGROUND
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            setOnLongClickListener { onLongClick(); true }
        }
    }

    /** Filled pill button. */
    fun pill(ctx: Context, label: String, fill: Int, textColor: Int, onClick: () -> Unit): TextView {
        val r = dp(ctx, 14f).toFloat()
        return TextView(ctx).apply {
            text = label
            setTextColor(textColor)
            textSize = 15f
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 18f), dp(ctx, 14f), dp(ctx, 18f), dp(ctx, 14f))
            background = rippleBg(fill, r)
            isClickable = true
            setOnClickListener { onClick() }
        }
    }

    /** Outlined (secondary) pill button. */
    fun outlinePill(ctx: Context, label: String, onClick: () -> Unit): TextView {
        val r = dp(ctx, 14f).toFloat()
        return TextView(ctx).apply {
            text = label
            setTextColor(TEXT)
            textSize = 15f
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 18f), dp(ctx, 14f), dp(ctx, 18f), dp(ctx, 14f))
            background = rippleStroke(SURFACE, BORDER, r, ctx)
            isClickable = true
            setOnClickListener { onClick() }
        }
    }

    fun title(ctx: Context, text: String): TextView = TextView(ctx).apply {
        this.text = text
        setTextColor(TEXT)
        textSize = 26f
        setTypeface(Typeface.DEFAULT_BOLD)
    }

    fun caption(ctx: Context, text: String): TextView = TextView(ctx).apply {
        this.text = text
        setTextColor(MUTED)
        textSize = 13f
    }

    fun rowParams(weight: Float): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, weight)

    fun cellParams(ctx: Context, weight: Float): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
            val m = dp(ctx, 6f)
            setMargins(m, m, m, m)
        }

    fun spacerCell(ctx: Context): View = View(ctx).apply {
        layoutParams = cellParams(ctx, 1f)
    }
}
