package com.sahl.calc

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.aly.typography.ArabicFonts
import java.util.Locale

/**
 * Pure-platform Sahl UI kit for SahlCalc.
 * Zero AndroidX / Material, zero AlertDialog.Builder, zero stock Switch/SeekBar.
 */
object SahlUi {
    const val EMERALD_BG = 0xFF0F1715.toInt()
    const val EMERALD_SURFACE = 0xFF18221F.toInt()
    const val EMERALD_ELEVATED = 0xFF1E2925.toInt()
    const val EMERALD_LIGHT = 0xFF1E8A70.toInt()
    const val EMERALD_DARK = 0xFF0A2A23.toInt()
    const val EMERALD_CLASSIC = 0xFF0B5D4B.toInt()
    const val EMERALD_CLASSIC_DARK = 0xFF073D32.toInt()
    const val GOLD = 0xFFE2C25B.toInt()
    const val GOLD_LIGHT = 0xFFD4AF37.toInt()

    const val PREFS = "sahl_calc"

    class Palette(val dark: Boolean) {
        val bg = if (dark) EMERALD_BG else 0xFFF7F5EE.toInt()
        val surface = if (dark) EMERALD_SURFACE else 0xFFFFFFFF.toInt()
        val surfaceAlt = if (dark) EMERALD_ELEVATED else 0xFFF7F4EC.toInt()
        val keyNum = if (dark) 0xFF1B2623.toInt() else 0xFFFFFFFF.toInt()
        val keyOp = if (dark) 0xFF16342A.toInt() else 0xFFE2F2EA.toInt()
        val keySci = if (dark) 0xFF131C1A.toInt() else 0xFFEDE8DC.toInt()
        val ink = if (dark) 0xFFEDEBE4.toInt() else 0xFF1B2A26.toInt()
        val muted = if (dark) 0xFF9BA8A3.toInt() else 0xFF5E6B66.toInt()
        val ring = if (dark) 0xFF2A3531.toInt() else 0xFFDDD8CC.toInt()
        val accent = if (dark) EMERALD_LIGHT else EMERALD_CLASSIC
        val accentDark = if (dark) EMERALD_DARK else EMERALD_CLASSIC_DARK
        val accentSoft = if (dark) 0xFF16342A.toInt() else 0xFFE2F2EA.toInt()
        val accentInk = Color.WHITE
        val green = if (dark) EMERALD_LIGHT else EMERALD_CLASSIC
        val greenSoft = if (dark) 0xFF16342A.toInt() else 0xFFE2F2EA.toInt()
        val gold = if (dark) GOLD else GOLD_LIGHT
        val red = if (dark) 0xFFF08080.toInt() else 0xFFB23A3A.toInt()
        val redSoft = if (dark) 0xFF3A1E1E.toInt() else 0xFFFBE5E5.toInt()
    }

    class Action(
        val label: String,
        val primary: Boolean = false,
        val dismiss: Boolean = true,
        val danger: Boolean = false,
        val onClick: () -> Unit = {},
    )

    class Option(
        val label: String,
        val icon: Int = 0,
        val selected: Boolean = false,
        val tint: Int? = null,
        val onClick: () -> Unit,
    )

    // ------------------------------------------------------------------ preferences

    fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun langPref(c: Context): String = prefs(c).getString("lang", "system") ?: "system"
    fun setLangPref(c: Context, v: String) { prefs(c).edit().putString("lang", v).apply() }

    /** Defaults to "dark" (Dark Emerald & Sahl Gold). Supports "dark" | "light" | "system". */
    fun themePref(c: Context): String = prefs(c).getString("theme", "dark") ?: "dark"
    fun setThemePref(c: Context, v: String) { prefs(c).edit().putString("theme", v).apply() }

    fun numeralStyle(c: Context): NumeralStyle = when (prefs(c).getString("numerals", null)) {
        NumeralStyle.EASTERN.name -> NumeralStyle.EASTERN
        NumeralStyle.WESTERN.name -> NumeralStyle.WESTERN
        else -> if (isArabic(c)) NumeralStyle.EASTERN else NumeralStyle.WESTERN
    }

    fun setNumeralStyle(c: Context, style: NumeralStyle) {
        prefs(c).edit().putString("numerals", style.name).apply()
    }

    fun angleUnit(c: Context): AngleUnit = when (prefs(c).getString("angle_unit", AngleUnit.DEG.name)) {
        AngleUnit.RAD.name -> AngleUnit.RAD
        else -> AngleUnit.DEG
    }

    fun setAngleUnit(c: Context, unit: AngleUnit) {
        prefs(c).edit().putString("angle_unit", unit.name).apply()
    }

    fun hapticsEnabled(c: Context): Boolean = prefs(c).getBoolean("haptics", true)
    fun setHapticsEnabled(c: Context, enabled: Boolean) {
        prefs(c).edit().putBoolean("haptics", enabled).apply()
    }

    fun sciExpanded(c: Context): Boolean = prefs(c).getBoolean("sci_expanded", false)
    fun setSciExpanded(c: Context, expanded: Boolean) {
        prefs(c).edit().putBoolean("sci_expanded", expanded).apply()
    }

    fun localize(base: Context): Context {
        val lang = langPref(base)
        if (lang == "system") return base
        val cfg = Configuration(base.resources.configuration)
        val locale = Locale(lang)
        cfg.setLocale(locale)
        cfg.setLayoutDirection(locale)
        return base.createConfigurationContext(cfg)
    }

    fun isArabic(ctx: Context): Boolean = ctx.resources.configuration.locales[0].language == "ar"

    fun isDark(ctx: Context): Boolean = when (themePref(ctx)) {
        "light" -> false
        "system" -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        else -> true
    }

    fun palette(ctx: Context) = Palette(isDark(ctx))
    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()
    fun applyFont(window: Window?) { runCatching { ArabicFonts.watch(window) } }

    // ------------------------------------------------------------------ edge-to-edge

    fun edgeToEdge(a: Activity) {
        val w = a.window
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false)
        } else {
            @Suppress("DEPRECATION")
            w.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        @Suppress("DEPRECATION")
        run { w.statusBarColor = Color.TRANSPARENT; w.navigationBarColor = Color.TRANSPARENT }
        if (Build.VERSION.SDK_INT >= 28) {
            w.attributes = w.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            w.isNavigationBarContrastEnforced = false
        }
    }

    fun applySystemBarAppearance(a: Activity, p: Palette) {
        val light = !p.dark
        if (Build.VERSION.SDK_INT >= 30) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            a.window.insetsController?.setSystemBarsAppearance(if (light) mask else 0, mask)
        } else {
            @Suppress("DEPRECATION")
            run {
                var f = a.window.decorView.systemUiVisibility
                val bits = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                f = if (light) f or bits else f and bits.inv()
                a.window.decorView.systemUiVisibility = f
            }
        }
    }

    fun applyInsets(view: View) {
        val l = view.paddingLeft; val t = view.paddingTop; val r = view.paddingRight; val b = view.paddingBottom
        view.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val ime = insets.getInsets(WindowInsets.Type.ime())
                v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + maxOf(bars.bottom, ime.bottom))
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    l + insets.systemWindowInsetLeft,
                    t + insets.systemWindowInsetTop,
                    r + insets.systemWindowInsetRight,
                    b + insets.systemWindowInsetBottom,
                )
            }
            insets
        }
        view.requestApplyInsets()
    }

    // ------------------------------------------------------------------ drawables

    fun shape(fill: Int, radiusPx: Int, strokePx: Int = 0, stroke: Int = Color.TRANSPARENT) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = radiusPx.toFloat()
        if (strokePx > 0) setStroke(strokePx, stroke)
    }

    fun oval(fill: Int, strokePx: Int = 0, stroke: Int = Color.TRANSPARENT) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        if (strokePx > 0) setStroke(strokePx, stroke)
    }

    fun ripple(content: Drawable?, color: Int, radiusPx: Int): Drawable {
        val mask = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = radiusPx.toFloat() }
        val rippleColor = Color.argb(46, Color.red(color), Color.green(color), Color.blue(color))
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    // ------------------------------------------------------------------ building blocks

    fun lp(
        w: Int = MATCH_PARENT,
        h: Int = WRAP_CONTENT,
        weight: Float = 0f,
        top: Int = 0,
        bottom: Int = 0,
        start: Int = 0,
        end: Int = 0,
    ) = LinearLayout.LayoutParams(w, h, weight).apply {
        topMargin = top; bottomMargin = bottom; marginStart = start; marginEnd = end
    }

    fun label(ctx: Context, text: CharSequence, p: Palette, sizeSp: Float = 14f, bold: Boolean = false, color: Int = p.ink) =
        TextView(ctx).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(0f, 1.15f)
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }

    fun icon(ctx: Context, res: Int, tint: Int, sizeDp: Int = 22) = ImageView(ctx).apply {
        setImageResource(res)
        imageTintList = ColorStateList.valueOf(tint)
        layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun iconButton(ctx: Context, res: Int, desc: String, p: Palette, tint: Int = p.ink, onClick: () -> Unit) =
        ImageView(ctx).apply {
            setImageResource(res)
            imageTintList = ColorStateList.valueOf(tint)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = desc
            background = ripple(null, p.gold, dp(ctx, 22))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42))
        }

    fun pillButton(ctx: Context, text: String, primary: Boolean, p: Palette, danger: Boolean = false, onClick: () -> Unit): TextView {
        val r = dp(ctx, 22)
        val fg = when {
            primary -> p.accentInk
            danger -> p.red
            else -> p.ink
        }
        val fill = when {
            primary && danger -> p.red
            primary -> p.accent
            else -> Color.TRANSPARENT
        }
        val stroke = if (danger) p.red else p.ring
        return TextView(ctx).apply {
            this.text = text
            textSize = 14.5f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(fg)
            minHeight = dp(ctx, 44)
            setPadding(dp(ctx, 18), dp(ctx, 10), dp(ctx, 18), dp(ctx, 10))
            background = ripple(
                if (primary) shape(fill, r) else shape(Color.TRANSPARENT, r, dp(ctx, 1), stroke),
                if (primary) Color.WHITE else p.gold,
                r,
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    fun chip(ctx: Context, text: String, p: Palette, selected: Boolean = false, onClick: () -> Unit): TextView {
        val r = dp(ctx, 16)
        val fg = if (selected) p.accent else p.muted
        val bg = if (selected) p.accentSoft else Color.TRANSPARENT
        val stroke = if (selected) p.accent else p.ring
        return TextView(ctx).apply {
            this.text = text
            textSize = 12.5f
            setTypeface(typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
            setTextColor(fg)
            gravity = Gravity.CENTER
            isSingleLine = true
            minHeight = dp(ctx, 32)
            setPadding(dp(ctx, 12), dp(ctx, 5), dp(ctx, 12), dp(ctx, 5))
            background = ripple(shape(bg, r, dp(ctx, 1), stroke), p.gold, r)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    fun numberField(ctx: Context, hint: String, p: Palette): EditText = EditText(ctx).apply {
        this.hint = hint
        setHintTextColor(p.muted)
        setTextColor(p.ink)
        textSize = 16f
        isSingleLine = true
        gravity = Gravity.CENTER_VERTICAL
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        inputType = android.text.InputType.TYPE_CLASS_NUMBER or
            android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or
            android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
        background = shape(p.surfaceAlt, dp(ctx, 14), dp(ctx, 1), p.ring)
        setPadding(dp(ctx, 14), dp(ctx, 11), dp(ctx, 14), dp(ctx, 11))
    }

    fun textField(ctx: Context, hint: String, p: Palette): EditText = EditText(ctx).apply {
        this.hint = hint
        setHintTextColor(p.muted)
        setTextColor(p.ink)
        textSize = 15f
        isSingleLine = true
        gravity = Gravity.CENTER_VERTICAL
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        background = shape(p.surfaceAlt, dp(ctx, 14), dp(ctx, 1), p.ring)
        setPadding(dp(ctx, 14), dp(ctx, 11), dp(ctx, 14), dp(ctx, 11))
    }

    fun card(ctx: Context, p: Palette, padDp: Int = 14) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(p.surface, dp(ctx, 20), dp(ctx, 1), p.ring)
        setPadding(dp(ctx, padDp), dp(ctx, padDp), dp(ctx, padDp), dp(ctx, padDp))
    }

    // ------------------------------------------------------------------ custom dialogs & sheets

    private class MaxHeightScrollView(ctx: Context, private val maxPx: Int) : ScrollView(ctx) {
        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(maxPx, MeasureSpec.AT_MOST))
        }
    }

    private fun baseDialog(activity: Activity): Dialog = Dialog(activity).apply {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window?.apply {
            setBackgroundDrawable(shape(Color.TRANSPARENT, 0))
            @Suppress("DEPRECATION")
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }

    private fun show(dialog: Dialog, root: View, activity: Activity, bottom: Boolean) {
        root.layoutDirection = if (isArabic(activity)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        dialog.setContentView(root)
        dialog.window?.apply {
            val dm = activity.resources.displayMetrics
            val w = if (bottom) MATCH_PARENT else minOf((dm.widthPixels * 0.92f).toInt(), dp(activity, 460))
            setLayout(w, WRAP_CONTENT)
            setGravity(if (bottom) Gravity.BOTTOM else Gravity.CENTER)
        }
        applyFont(dialog.window)
        if (!activity.isFinishing && !activity.isDestroyed) dialog.show()
    }

    private fun actionsRow(ctx: Context, dialog: Dialog, actions: List<Action>, p: Palette): View {
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        actions.forEachIndexed { i, a ->
            val b = pillButton(ctx, a.label, a.primary, p, a.danger) {
                if (a.dismiss) dialog.dismiss()
                a.onClick()
            }
            row.addView(b, lp(0, WRAP_CONTENT, 1f, start = if (i > 0) dp(ctx, 8) else 0))
        }
        return row
    }

    fun confirm(
        activity: Activity,
        title: String,
        message: CharSequence,
        confirmLabel: String,
        danger: Boolean = false,
        onConfirm: () -> Unit,
    ): Dialog {
        val p = palette(activity)
        val dialog = baseDialog(activity)
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 20), dp(activity, 20), dp(activity, 16))
            background = shape(p.surface, dp(activity, 24), dp(activity, 1), p.ring)
        }
        card.addView(label(activity, title, p, 18.5f, bold = true))
        card.addView(label(activity, message, p, 14f, color = p.muted).apply {
            setPadding(0, dp(activity, 10), 0, 0)
        })
        card.addView(
            actionsRow(
                activity,
                dialog,
                listOf(
                    Action(activity.getString(R.string.cancel)),
                    Action(confirmLabel, primary = true, danger = danger, onClick = onConfirm),
                ),
                p,
            ),
            lp(top = dp(activity, 18)),
        )
        show(dialog, card, activity, false)
        return dialog
    }

    fun bottomSheet(
        activity: Activity,
        title: String,
        content: View,
        actions: List<Action> = emptyList(),
        headerAction: View? = null,
    ): Dialog {
        val p = palette(activity)
        val dialog = baseDialog(activity)
        val top = dp(activity, 26).toFloat()
        val sheet = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 18), dp(activity, 10), dp(activity, 18), dp(activity, 16))
            background = GradientDrawable().apply {
                setColor(p.surface)
                cornerRadii = floatArrayOf(top, top, top, top, 0f, 0f, 0f, 0f)
                setStroke(dp(activity, 1), p.ring)
            }
        }
        sheet.addView(
            View(activity).apply { background = shape(p.ring, dp(activity, 3)) },
            LinearLayout.LayoutParams(dp(activity, 40), dp(activity, 4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(activity, 12)
            },
        )
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 4), 0, dp(activity, 4), dp(activity, 8))
            addView(label(activity, title, p, 18f, bold = true), lp(0, WRAP_CONTENT, 1f))
            if (headerAction != null) addView(headerAction)
        }
        sheet.addView(header)
        val maxH = (activity.resources.displayMetrics.heightPixels * 0.72f).toInt()
        sheet.addView(MaxHeightScrollView(activity, maxH).apply { addView(content) }, lp())
        if (actions.isNotEmpty()) sheet.addView(actionsRow(activity, dialog, actions, p), lp(top = dp(activity, 12)))
        val base = dp(activity, 16)
        sheet.setOnApplyWindowInsetsListener { v, insets ->
            val b = if (Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(WindowInsets.Type.navigationBars() or WindowInsets.Type.ime()).bottom
            } else {
                @Suppress("DEPRECATION") insets.systemWindowInsetBottom
            }
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, base + b)
            insets
        }
        show(dialog, sheet, activity, true)
        return dialog
    }

    fun sheetRow(
        ctx: Context,
        p: Palette,
        text: String,
        iconRes: Int,
        trailing: String? = null,
        selected: Boolean? = null,
        onClick: () -> Unit,
    ): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(ctx, 50)
        setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
        background = ripple(if (selected == true) shape(p.accentSoft, dp(ctx, 14)) else null, p.gold, dp(ctx, 14))
        if (iconRes != 0) {
            addView(icon(ctx, iconRes, if (selected == true) p.accent else p.muted).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(ctx, 14)
            })
        }
        addView(label(ctx, text, p, 15f, bold = selected == true), lp(0, WRAP_CONTENT, 1f))
        if (trailing != null) addView(label(ctx, trailing, p, 13f, color = p.muted))
        if (selected != null) {
            addView(
                icon(ctx, if (selected) R.drawable.ic_radio_on else R.drawable.ic_radio_off, if (selected) p.accent else p.muted, 22).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginStart = dp(ctx, 10)
                },
            )
        }
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    /** Custom Sahl pill toggle row (emerald track + thin 1.5dp gold outline + pure white thumb). */
    fun toggleRow(ctx: Context, p: Palette, text: String, iconRes: Int, checked: Boolean, onClick: () -> Unit): LinearLayout =
        sheetRow(ctx, p, text, iconRes, onClick = onClick).apply {
            val thumb = dp(ctx, 18)
            val offTrack = if (p.dark) 0xFF2B3A35.toInt() else 0xFFD5DCD9.toInt()
            val strokePx = (1.5f * ctx.resources.displayMetrics.density + 0.5f).toInt().coerceAtLeast(1)
            val track = FrameLayout(ctx).apply {
                background = shape(
                    if (checked) p.green else offTrack,
                    dp(ctx, 14),
                    if (checked) strokePx else 0,
                    if (checked) p.gold else Color.TRANSPARENT,
                )
                addView(
                    View(ctx).apply { background = oval(Color.WHITE) },
                    FrameLayout.LayoutParams(thumb, thumb, Gravity.CENTER_VERTICAL or (if (checked) Gravity.END else Gravity.START))
                        .apply { marginStart = dp(ctx, 3); marginEnd = dp(ctx, 3) },
                )
            }
            addView(track, lp(dp(ctx, 44), dp(ctx, 26), start = dp(ctx, 10)))
        }

    fun optionsSheet(activity: Activity, title: String, options: List<Option>): Dialog {
        val p = palette(activity)
        val col = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        lateinit var d: Dialog
        options.forEach { o ->
            col.addView(sheetRow(activity, p, o.label, o.icon, selected = o.selected) { d.dismiss(); o.onClick() })
        }
        d = bottomSheet(activity, title, col)
        return d
    }
}
