package com.sahl.calc

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.sahl.calc.SahlUi.dp
import com.sahl.calc.SahlUi.lp
import java.math.BigDecimal

/**
 * SahlCalc: pure-platform Arabic/English Emerald & Gold calculator with:
 * 1) Basic + expandable scientific BigDecimal calculator & live preview
 * 2) Local persistent history sheet (last 100 entries)
 * 3) Offline unit converter across 8 categories (incl. biomedical pressure units)
 * 4) Quick percentage, % change, and discount/VAT calculators
 */
class MainActivity : Activity() {

    private enum class Tab { CALC, CONVERT, PERCENT }

    private lateinit var p: SahlUi.Palette
    private var numeralStyle = NumeralStyle.WESTERN
    private var angleUnit = AngleUnit.DEG
    private var sciOpen = false
    private var haptics = true
    private var activeTab = Tab.CALC

    // Calculator state
    private var expression = ""
    private var justEvaluated = false
    private var exprView: TextView? = null
    private var previewView: TextView? = null
    private var exprScroll: HorizontalScrollView? = null
    private var sciContainer: LinearLayout? = null
    private var sciToggleChip: TextView? = null
    private var angleChip: TextView? = null
    private var displayCardView: LinearLayout? = null
    private var basicKeyRows: List<LinearLayout> = emptyList()

    // Converter state
    private var convCategory = UnitCategory.LENGTH
    private var convFromIndex = 2 // m
    private var convToIndex = 3   // km
    private var convInputText = "1"

    // Percentage state
    private var pctOfPercent = "15"
    private var pctOfBase = "200"
    private var chgFrom = "100"
    private var chgTo = "125"
    private var discPrice = "250"
    private var discPct = "20"
    private var vatPct = "15"

    private lateinit var contentFrame: FrameLayout
    private lateinit var tabBar: LinearLayout

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(SahlUi.localize(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let {
            expression = it.getString("expr", "")
            justEvaluated = it.getBoolean("just_eval", false)
            activeTab = Tab.entries.getOrElse(it.getInt("tab", 0)) { Tab.CALC }
            convCategory = UnitCategory.entries.getOrElse(it.getInt("conv_cat", 0)) { UnitCategory.LENGTH }
            convFromIndex = it.getInt("conv_from", 0).coerceIn(0, convCategory.units.lastIndex)
            convToIndex = it.getInt("conv_to", 1).coerceIn(0, convCategory.units.lastIndex)
            convInputText = it.getString("conv_val", "1")
        }

        SahlUi.edgeToEdge(this)
        p = SahlUi.palette(this)
        numeralStyle = SahlUi.numeralStyle(this)
        angleUnit = SahlUi.angleUnit(this)
        sciOpen = SahlUi.sciExpanded(this)
        haptics = SahlUi.hapticsEnabled(this)

        buildShell()
        SahlUi.applySystemBarAppearance(this, p)
        SahlUi.applyFont(window)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("expr", expression)
        outState.putBoolean("just_eval", justEvaluated)
        outState.putInt("tab", activeTab.ordinal)
        outState.putInt("conv_cat", convCategory.ordinal)
        outState.putInt("conv_from", convFromIndex)
        outState.putInt("conv_to", convToIndex)
        outState.putString("conv_val", convInputText)
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            layoutDirection = if (SahlUi.isArabic(this@MainActivity)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        SahlUi.applyInsets(root)

        // Header bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(this@MainActivity, 16), dp(this@MainActivity, 10), dp(this@MainActivity, 10), dp(this@MainActivity, 6))
        }
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brand.addView(View(this).apply {
            background = SahlUi.oval(p.gold)
        }, lp(dp(this, 8), dp(this, 8), end = dp(this, 8)))
        brand.addView(SahlUi.label(this, getString(R.string.app_name), p, 19f, bold = true))
        header.addView(brand, lp(0, WRAP_CONTENT, 1f))

        // Quick numeral toggle pill (١٢٣ / 123)
        val numToggleLabel = if (numeralStyle == NumeralStyle.EASTERN) "١٢٣" else "123"
        header.addView(
            SahlUi.chip(this, numToggleLabel, p, selected = numeralStyle == NumeralStyle.EASTERN) {
                haptic(header)
                numeralStyle = if (numeralStyle == NumeralStyle.EASTERN) NumeralStyle.WESTERN else NumeralStyle.EASTERN
                SahlUi.setNumeralStyle(this, numeralStyle)
                recreate()
            },
            lp(WRAP_CONTENT, WRAP_CONTENT, end = dp(this, 4)),
        )

        header.addView(
            SahlUi.iconButton(this, R.drawable.ic_history, getString(R.string.desc_history), p, tint = p.ink) {
                haptic(header)
                openHistorySheet()
            },
        )
        header.addView(
            SahlUi.iconButton(this, R.drawable.ic_settings, getString(R.string.desc_settings), p, tint = p.ink) {
                haptic(header)
                openSettingsSheet()
            },
        )
        root.addView(header)

        // Content area
        contentFrame = FrameLayout(this)
        root.addView(contentFrame, lp(MATCH_PARENT, 0, 1f))

        // Bottom 3-tab navigation bar
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(p.surface)
            setPadding(dp(this@MainActivity, 10), dp(this@MainActivity, 6), dp(this@MainActivity, 10), dp(this@MainActivity, 8))
        }
        val divider = View(this).apply { setBackgroundColor(p.ring) }
        root.addView(divider, lp(MATCH_PARENT, dp(this, 1)))
        root.addView(tabBar, lp(MATCH_PARENT, WRAP_CONTENT))

        setContentView(root)
        renderTabBar()
        renderActiveTab()
    }

    private fun renderTabBar() {
        tabBar.removeAllViews()
        val tabs = listOf(
            Triple(Tab.CALC, R.string.tab_calc, R.drawable.ic_calc),
            Triple(Tab.CONVERT, R.string.tab_convert, R.drawable.ic_convert),
            Triple(Tab.PERCENT, R.string.tab_percent, R.drawable.ic_percent),
        )
        tabs.forEach { (tab, labelRes, iconRes) ->
            val selected = tab == activeTab
            val tint = if (selected) p.accent else p.muted
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(this@MainActivity, 6), dp(this@MainActivity, 6), dp(this@MainActivity, 6), dp(this@MainActivity, 6))
                background = SahlUi.ripple(
                    if (selected) SahlUi.shape(p.accentSoft, dp(this@MainActivity, 14)) else null,
                    p.gold,
                    dp(this@MainActivity, 14),
                )
                addView(SahlUi.icon(this@MainActivity, iconRes, tint, 21))
                addView(
                    SahlUi.label(this@MainActivity, getString(labelRes), p, 11.5f, bold = selected, color = tint).apply {
                        gravity = Gravity.CENTER
                        textAlignment = View.TEXT_ALIGNMENT_CENTER
                    },
                    lp(WRAP_CONTENT, WRAP_CONTENT, top = dp(this@MainActivity, 2)),
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (activeTab != tab) {
                        haptic(this)
                        activeTab = tab
                        renderTabBar()
                        renderActiveTab()
                    }
                }
            }
            tabBar.addView(item, lp(0, WRAP_CONTENT, 1f))
        }
    }

    private fun renderActiveTab() {
        contentFrame.removeAllViews()
        val view = when (activeTab) {
            Tab.CALC -> buildCalculatorTab()
            Tab.CONVERT -> buildConverterTab()
            Tab.PERCENT -> buildPercentTab()
        }
        contentFrame.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    // ------------------------------------------------------------------ TAB 1: CALCULATOR

    private fun buildCalculatorTab(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 6), dp(this@MainActivity, 14), dp(this@MainActivity, 10))
        }

        // Display card: pin modeRow to top padding, shrink only the middle spacer
        val displayCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            background = SahlUi.shape(p.surface, dp(this@MainActivity, 24), dp(this@MainActivity, 1), p.ring)
            setPadding(dp(this@MainActivity, 18), dp(this@MainActivity, 12), dp(this@MainActivity, 18), dp(this@MainActivity, 12))
        }.also { displayCardView = it }

        // Mode chips row inside display card (always unclipped at top)
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(this@MainActivity, 36)
        }
        val sciChip = SahlUi.chip(this, getString(R.string.sci_mode), p, selected = sciOpen) {
            haptic(displayCard)
            sciOpen = !sciOpen
            SahlUi.setSciExpanded(this, sciOpen)
            sciContainer?.visibility = if (sciOpen) View.VISIBLE else View.GONE
            sciToggleChip?.let { updateChipStyle(it, sciOpen) }
            angleChip?.visibility = if (sciOpen) View.VISIBLE else View.GONE
            applyCalculatorDensity()
            updateDisplay()
        }.also { sciToggleChip = it }

        val degChip = SahlUi.chip(
            this,
            if (angleUnit == AngleUnit.DEG) getString(R.string.deg) else getString(R.string.rad),
            p,
            selected = true,
        ) {
            haptic(displayCard)
            angleUnit = if (angleUnit == AngleUnit.DEG) AngleUnit.RAD else AngleUnit.DEG
            SahlUi.setAngleUnit(this, angleUnit)
            angleChip?.text = if (angleUnit == AngleUnit.DEG) getString(R.string.deg) else getString(R.string.rad)
            updateDisplay()
        }.apply {
            visibility = if (sciOpen) View.VISIBLE else View.GONE
        }.also { angleChip = it }

        val copyBtn = SahlUi.iconButton(this, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
            haptic(displayCard)
            val target = currentCopyValue()
            if (target.isNotEmpty()) copyText(target)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(this@MainActivity, 38), dp(this@MainActivity, 38))
        }

        modeRow.addView(sciChip)
        modeRow.addView(degChip, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this, 8)))
        modeRow.addView(View(this), lp(0, 1, 1f))
        modeRow.addView(copyBtn)
        displayCard.addView(modeRow, lp(MATCH_PARENT, WRAP_CONTENT))

        // Spacer pushes expression/result to bottom while keeping modeRow pinned at top
        displayCard.addView(View(this), lp(MATCH_PARENT, 0, 1f))

        // Expression horizontal scroll (always LTR for clean math order)
        exprView = TextView(this).apply {
            textSize = if (sciOpen) 32f else 36f
            setTextColor(p.ink)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            maxLines = 1
            includeFontPadding = false
            gravity = Gravity.END
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
        }
        exprScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            addView(exprView, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.END))
        }
        displayCard.addView(exprScroll, lp(MATCH_PARENT, WRAP_CONTENT, top = dp(this, 4)))

        // Live preview result
        previewView = TextView(this).apply {
            textSize = 20f
            setTextColor(p.muted)
            includeFontPadding = false
            gravity = Gravity.END
            maxLines = 1
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
            minHeight = dp(this@MainActivity, 26)
        }
        displayCard.addView(previewView, lp(MATCH_PARENT, WRAP_CONTENT, top = dp(this, 4)))

        col.addView(displayCard, lp(MATCH_PARENT, 0, 1f, bottom = dp(this, if (sciOpen) 8 else 10)))

        // Expandable scientific keypad
        val sciPad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (sciOpen) View.VISIBLE else View.GONE
        }.also { sciContainer = it }

        val sciRow1 = listOf("sin" to "sin(", "cos" to "cos(", "tan" to "tan(", "log" to "log(", "ln" to "ln(")
        val sciRow2 = listOf("(" to "(", ")" to ")", "√" to "√(", "xʸ" to "^", "π" to "π", "e" to "e")
        sciPad.addView(buildKeyRow(sciRow1.map { (lbl, ins) -> KeySpec(lbl, KeyStyle.SCI) { appendExpr(ins) } }, 40))
        sciPad.addView(buildKeyRow(sciRow2.map { (lbl, ins) -> KeySpec(lbl, KeyStyle.SCI) { appendExpr(ins) } }, 40), lp(top = dp(this, 5)))
        col.addView(sciPad, lp(MATCH_PARENT, WRAP_CONTENT, bottom = dp(this, 6)))

        // Basic 4x5 keypad (always LTR so digits read 7-8-9 naturally)
        val keypad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val d = { n: Int -> NumeralFormatter.digitLabel(n, numeralStyle) }
        val rows = listOf(
            listOf(
                KeySpec("AC", KeyStyle.CLEAR) { clearAll() },
                KeySpec("(", KeyStyle.OP) { appendExpr("(") },
                KeySpec("%", KeyStyle.OP) { appendExpr("%") },
                KeySpec("÷", KeyStyle.OP) { appendOperator("÷") },
            ),
            listOf(
                KeySpec(d(7), KeyStyle.NUM) { appendDigit("7") },
                KeySpec(d(8), KeyStyle.NUM) { appendDigit("8") },
                KeySpec(d(9), KeyStyle.NUM) { appendDigit("9") },
                KeySpec("×", KeyStyle.OP) { appendOperator("×") },
            ),
            listOf(
                KeySpec(d(4), KeyStyle.NUM) { appendDigit("4") },
                KeySpec(d(5), KeyStyle.NUM) { appendDigit("5") },
                KeySpec(d(6), KeyStyle.NUM) { appendDigit("6") },
                KeySpec("−", KeyStyle.OP) { appendOperator("−") },
            ),
            listOf(
                KeySpec(d(1), KeyStyle.NUM) { appendDigit("1") },
                KeySpec(d(2), KeyStyle.NUM) { appendDigit("2") },
                KeySpec(d(3), KeyStyle.NUM) { appendDigit("3") },
                KeySpec("+", KeyStyle.OP) { appendOperator("+") },
            ),
            listOf(
                KeySpec(d(0), KeyStyle.NUM) { appendDigit("0") },
                KeySpec(".", KeyStyle.NUM) { appendDot() },
                KeySpec("⌫", KeyStyle.BACKSPACE, iconRes = R.drawable.ic_backspace) { backspace() },
                KeySpec("=", KeyStyle.EQUALS) { commitEvaluation() },
            ),
        )
        val rowHeightDp = if (sciOpen) 50 else 60
        val rowGapDp = if (sciOpen) 6 else 7
        val createdRows = mutableListOf<LinearLayout>()
        rows.forEachIndexed { idx, rowKeys ->
            val r = buildKeyRow(rowKeys, rowHeightDp)
            createdRows.add(r)
            keypad.addView(r, lp(top = if (idx > 0) dp(this, rowGapDp) else 0))
        }
        basicKeyRows = createdRows
        col.addView(keypad)

        updateDisplay()
        return col
    }

    private fun applyCalculatorDensity() {
        val rowHeightPx = dp(this, if (sciOpen) 50 else 60)
        val rowGapPx = dp(this, if (sciOpen) 6 else 7)
        basicKeyRows.forEachIndexed { idx, row ->
            (row.layoutParams as? LinearLayout.LayoutParams)?.apply {
                topMargin = if (idx > 0) rowGapPx else 0
                row.layoutParams = this
            }
            for (i in 0 until row.childCount) {
                val child = row.getChildAt(i)
                (child.layoutParams as? LinearLayout.LayoutParams)?.apply {
                    height = rowHeightPx
                    child.layoutParams = this
                }
            }
        }
        displayCardView?.let { dc ->
            (dc.layoutParams as? LinearLayout.LayoutParams)?.apply {
                bottomMargin = dp(this@MainActivity, if (sciOpen) 8 else 10)
                dc.layoutParams = this
            }
        }
    }

    private enum class KeyStyle { NUM, OP, SCI, CLEAR, BACKSPACE, EQUALS }

    private data class KeySpec(
        val label: String,
        val style: KeyStyle,
        val iconRes: Int = 0,
        val onClick: () -> Unit,
    )

    private fun buildKeyRow(keys: List<KeySpec>, heightDp: Int): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        keys.forEachIndexed { i, k ->
            val r = dp(this, if (k.style == KeyStyle.SCI) 14 else 18)
            val (bg, fg) = when (k.style) {
                KeyStyle.NUM -> p.keyNum to p.ink
                KeyStyle.OP -> p.keyOp to p.accent
                KeyStyle.SCI -> p.keySci to p.muted
                KeyStyle.CLEAR -> p.redSoft to p.red
                KeyStyle.BACKSPACE -> p.keyNum to p.muted
                KeyStyle.EQUALS -> p.accent to p.accentInk
            }
            val strokeColor = if (k.style == KeyStyle.EQUALS) Color.TRANSPARENT else p.ring
            val keyView: View = if (k.iconRes != 0) {
                ImageView(this).apply {
                    setImageResource(k.iconRes)
                    imageTintList = android.content.res.ColorStateList.valueOf(fg)
                    scaleType = ImageView.ScaleType.CENTER
                    contentDescription = getString(R.string.desc_backspace)
                    background = SahlUi.ripple(SahlUi.shape(bg, r, dp(this@MainActivity, 1), strokeColor), p.gold, r)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { haptic(this); k.onClick() }
                }
            } else {
                TextView(this).apply {
                    text = k.label
                    textSize = when (k.style) {
                        KeyStyle.SCI -> 14f
                        KeyStyle.OP, KeyStyle.EQUALS -> 24f
                        KeyStyle.CLEAR -> 17f
                        else -> 23f
                    }
                    setTextColor(fg)
                    setTypeface(
                        typeface,
                        if (k.style == KeyStyle.EQUALS || k.style == KeyStyle.OP || k.style == KeyStyle.CLEAR) {
                            Typeface.BOLD
                        } else {
                            Typeface.NORMAL
                        },
                    )
                    gravity = Gravity.CENTER
                    background = SahlUi.ripple(
                        SahlUi.shape(bg, r, if (k.style == KeyStyle.EQUALS) 0 else dp(this@MainActivity, 1), strokeColor),
                        if (k.style == KeyStyle.EQUALS) Color.WHITE else p.gold,
                        r,
                    )
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { haptic(this); k.onClick() }
                }
            }
            row.addView(keyView, lp(0, dp(this, heightDp), 1f, start = if (i > 0) dp(this, 7) else 0))
        }
        return row
    }

    private fun updateChipStyle(chip: TextView, selected: Boolean) {
        val r = dp(this, 16)
        chip.setTextColor(if (selected) p.accent else p.muted)
        chip.setTypeface(chip.typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
        chip.background = SahlUi.ripple(
            SahlUi.shape(if (selected) p.accentSoft else Color.TRANSPARENT, r, dp(this, 1), if (selected) p.accent else p.ring),
            p.gold,
            r,
        )
    }

    private fun appendDigit(d: String) {
        if (justEvaluated) {
            expression = ""
            justEvaluated = false
        }
        expression += d
        updateDisplay()
    }

    private fun appendDot() {
        if (justEvaluated) {
            expression = "0"
            justEvaluated = false
        }
        val tail = expression.takeLastWhile { it.isDigit() || it == '.' }
        if (tail.contains('.')) return
        if (tail.isEmpty()) expression += "0"
        expression += "."
        updateDisplay()
    }

    private fun appendOperator(op: String) {
        justEvaluated = false
        if (expression.isEmpty()) {
            if (op == "−") {
                expression = op
                updateDisplay()
            }
            return
        }
        val last = expression.last()
        if (last in charArrayOf('+', '−', '×', '÷', '^')) {
            expression = expression.dropLast(1) + op
        } else {
            expression += op
        }
        updateDisplay()
    }

    private fun appendExpr(token: String) {
        if (justEvaluated && (token == "π" || token == "e" || token.endsWith("("))) {
            expression = ""
        }
        justEvaluated = false
        expression += token
        updateDisplay()
    }

    private fun backspace() {
        justEvaluated = false
        if (expression.isEmpty()) return
        val funcSuffixes = listOf("sin(", "cos(", "tan(", "log(", "ln(", "√(")
        val match = funcSuffixes.firstOrNull { expression.endsWith(it) }
        expression = if (match != null) expression.dropLast(match.length) else expression.dropLast(1)
        updateDisplay()
    }

    private fun clearAll() {
        expression = ""
        justEvaluated = false
        updateDisplay()
    }

    private fun commitEvaluation() {
        if (expression.isBlank()) return
        when (val res = ExpressionEvaluator.evaluate(expression, angleUnit)) {
            is EvalResult.Ok -> {
                val rawFormatted = NumeralFormatter.format(res.value, NumeralStyle.WESTERN, grouping = false)
                val displayFormatted = NumeralFormatter.format(res.value, numeralStyle, grouping = true)
                HistoryStore.add(this, HistoryEntry(expression, rawFormatted))
                expression = rawFormatted.replace('−', '-')
                justEvaluated = true
                exprView?.text = displayFormatted
                previewView?.text = ""
                exprView?.textSize = fitExprSize(displayFormatted.length)
            }
            is EvalResult.Error -> {
                previewView?.setTextColor(p.red)
                previewView?.text = errorMessage(res.kind)
            }
        }
    }

    private fun updateDisplay() {
        val shownExpr = if (expression.isEmpty()) {
            NumeralFormatter.digitLabel(0, numeralStyle)
        } else {
            NumeralFormatter.formatExpression(expression, numeralStyle)
        }
        exprView?.text = shownExpr
        exprView?.setTextColor(if (expression.isEmpty()) p.muted else p.ink)
        exprView?.textSize = fitExprSize(shownExpr.length)

        previewView?.setTextColor(p.muted)
        if (expression.isEmpty() || justEvaluated) {
            previewView?.text = ""
        } else {
            val res = ExpressionEvaluator.evaluate(expression, angleUnit)
            previewView?.text = if (res is EvalResult.Ok) {
                "= " + NumeralFormatter.format(res.value, numeralStyle, grouping = true)
            } else {
                ""
            }
        }
        exprScroll?.post { exprScroll?.fullScroll(View.FOCUS_RIGHT) }
    }

    private fun fitExprSize(len: Int): Float = if (sciOpen) {
        when {
            len <= 10 -> 32f
            len <= 14 -> 27f
            len <= 20 -> 23f
            else -> 20f
        }
    } else {
        when {
            len <= 10 -> 38f
            len <= 14 -> 31f
            len <= 20 -> 25f
            else -> 21f
        }
    }

    private fun currentCopyValue(): String {
        val preview = previewView?.text?.toString()?.removePrefix("= ")?.trim().orEmpty()
        if (preview.isNotEmpty() && !preview.startsWith(getString(R.string.err_div_zero))) return preview
        return exprView?.text?.toString().orEmpty()
    }

    private fun errorMessage(kind: CalcError): String = when (kind) {
        CalcError.DIVIDE_BY_ZERO -> getString(R.string.err_div_zero)
        CalcError.INVALID_DOMAIN -> getString(R.string.err_domain)
        CalcError.SYNTAX_ERROR -> getString(R.string.err_syntax)
        CalcError.OVERFLOW -> getString(R.string.err_overflow)
    }

    // ------------------------------------------------------------------ TAB 2: UNIT CONVERTER

    private fun buildConverterTab(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 8), dp(this@MainActivity, 14), dp(this@MainActivity, 20))
        }

        // Category pills
        val catScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        UnitCategory.entries.forEachIndexed { idx, cat ->
            catRow.addView(
                SahlUi.chip(this, categoryLabel(cat), p, selected = cat == convCategory) {
                    haptic(catRow)
                    convCategory = cat
                    convFromIndex = 0
                    convToIndex = minOf(1, cat.units.lastIndex)
                    renderActiveTab()
                },
                lp(WRAP_CONTENT, WRAP_CONTENT, start = if (idx > 0) dp(this, 8) else 0),
            )
        }
        catScroll.addView(catRow)
        col.addView(catScroll, lp(bottom = dp(this, 12)))

        val fromUnit = convCategory.units[convFromIndex]
        val toUnit = convCategory.units[convToIndex]

        // Main conversion card
        val mainCard = SahlUi.card(this, p, 16)
        val inputField = SahlUi.numberField(this, getString(R.string.convert_value), p).apply {
            setText(convInputText)
            setSelection(text.length)
        }

        val unitSelectorsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val fromBtn = unitPickerButton(getString(R.string.convert_from), fromUnit.symbol) {
            pickUnit(getString(R.string.convert_from), convFromIndex) { idx ->
                convFromIndex = idx
                renderActiveTab()
            }
        }
        val swapBtn = SahlUi.iconButton(this, R.drawable.ic_swap, getString(R.string.swap_units), p, tint = p.accent) {
            haptic(mainCard)
            val tmp = convFromIndex
            convFromIndex = convToIndex
            convToIndex = tmp
            renderActiveTab()
        }
        val toBtn = unitPickerButton(getString(R.string.convert_to), toUnit.symbol) {
            pickUnit(getString(R.string.convert_to), convToIndex) { idx ->
                convToIndex = idx
                renderActiveTab()
            }
        }
        unitSelectorsRow.addView(fromBtn, lp(0, WRAP_CONTENT, 1f))
        unitSelectorsRow.addView(swapBtn, lp(dp(this, 42), dp(this, 42), start = dp(this, 6), end = dp(this, 6)))
        unitSelectorsRow.addView(toBtn, lp(0, WRAP_CONTENT, 1f))

        val resultValueView = TextView(this).apply {
            textSize = 30f
            setTextColor(p.accent)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
        }
        val resultRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(resultValueView, lp(0, WRAP_CONTENT, 1f))
            addView(
                SahlUi.iconButton(this@MainActivity, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                    haptic(mainCard)
                    val text = resultValueView.text?.toString().orEmpty()
                    if (text.isNotEmpty()) copyText(text)
                },
            )
        }

        mainCard.addView(SahlUi.label(this, getString(R.string.convert_value), p, 12.5f, color = p.muted))
        mainCard.addView(inputField, lp(top = dp(this, 6)))
        mainCard.addView(unitSelectorsRow, lp(top = dp(this, 12)))
        mainCard.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 14), bottom = dp(this, 12)))
        mainCard.addView(resultRow)
        col.addView(mainCard)

        // All units reference card
        val allCard = SahlUi.card(this, p, 14)
        allCard.addView(SahlUi.label(this, getString(R.string.all_units), p, 13f, bold = true, color = p.muted))
        val allList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        allCard.addView(allList, lp(top = dp(this, 8)))
        col.addView(allCard, lp(top = dp(this, 12)))

        fun refreshOutputs(raw: String) {
            val parsed = parseDecimal(raw)
            if (parsed == null) {
                resultValueView.text = "—"
                allList.removeAllViews()
                return
            }
            val converted = UnitConverter.convert(parsed, fromUnit, toUnit, convCategory)
            resultValueView.text = "${NumeralFormatter.format(converted, numeralStyle)} ${toUnit.symbol}"

            allList.removeAllViews()
            UnitConverter.convertAll(parsed, fromUnit, convCategory).forEachIndexed { idx, (unit, valBd) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(this@MainActivity, 4), dp(this@MainActivity, 7), dp(this@MainActivity, 4), dp(this@MainActivity, 7))
                    addView(SahlUi.label(this@MainActivity, unit.symbol, p, 14f, bold = unit.symbol == toUnit.symbol, color = if (unit.symbol == toUnit.symbol) p.accent else p.muted), lp(dp(this@MainActivity, 64), WRAP_CONTENT))
                    addView(
                        TextView(this@MainActivity).apply {
                            text = NumeralFormatter.format(valBd, numeralStyle)
                            textSize = 15f
                            setTextColor(if (unit.symbol == toUnit.symbol) p.accent else p.ink)
                            if (unit.symbol == toUnit.symbol) setTypeface(typeface, Typeface.BOLD)
                            gravity = Gravity.END
                            layoutDirection = View.LAYOUT_DIRECTION_LTR
                            textDirection = View.TEXT_DIRECTION_LTR
                        },
                        lp(0, WRAP_CONTENT, 1f),
                    )
                }
                if (idx > 0) allList.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1)))
                allList.addView(row)
            }
        }

        refreshOutputs(convInputText)
        inputField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                convInputText = s?.toString().orEmpty()
                refreshOutputs(convInputText)
            }
        })

        scroll.addView(col)
        return scroll
    }

    private fun unitPickerButton(caption: String, symbol: String, onClick: () -> Unit): LinearLayout {
        val r = dp(this, 14)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = SahlUi.ripple(SahlUi.shape(p.surfaceAlt, r, dp(this@MainActivity, 1), p.ring), p.gold, r)
            setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 8), dp(this@MainActivity, 12), dp(this@MainActivity, 8))
            addView(SahlUi.label(this@MainActivity, caption, p, 11f, color = p.muted))
            val row = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(SahlUi.label(this@MainActivity, symbol, p, 15.5f, bold = true), lp(0, WRAP_CONTENT, 1f))
                addView(SahlUi.icon(this@MainActivity, R.drawable.ic_expand_more, p.muted, 18))
            }
            addView(row, lp(top = dp(this@MainActivity, 2)))
            isClickable = true
            isFocusable = true
            setOnClickListener { haptic(this); onClick() }
        }
    }

    private fun pickUnit(title: String, selectedIdx: Int, onPick: (Int) -> Unit) {
        val options = convCategory.units.mapIndexed { idx, u ->
            SahlUi.Option(u.symbol, selected = idx == selectedIdx) { onPick(idx) }
        }
        SahlUi.optionsSheet(this, title, options)
    }

    private fun categoryLabel(cat: UnitCategory): String = getString(
        when (cat) {
            UnitCategory.LENGTH -> R.string.cat_length
            UnitCategory.WEIGHT -> R.string.cat_weight
            UnitCategory.TEMPERATURE -> R.string.cat_temperature
            UnitCategory.AREA -> R.string.cat_area
            UnitCategory.VOLUME -> R.string.cat_volume
            UnitCategory.SPEED -> R.string.cat_speed
            UnitCategory.DATA_SIZE -> R.string.cat_data
            UnitCategory.PRESSURE -> R.string.cat_pressure
        },
    )

    // ------------------------------------------------------------------ TAB 3: PERCENT & DISCOUNT

    private fun buildPercentTab(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 8), dp(this@MainActivity, 14), dp(this@MainActivity, 20))
        }

        // Card 1: X% of Y
        col.addView(buildPercentOfCard())
        // Card 2: % Change
        col.addView(buildPercentChangeCard(), lp(top = dp(this, 12)))
        // Card 3: Discount & VAT
        col.addView(buildDiscountVatCard(), lp(top = dp(this, 12)))

        scroll.addView(col)
        return scroll
    }

    private fun buildPercentOfCard(): View {
        val card = SahlUi.card(this, p, 16)
        card.addView(SahlUi.label(this, getString(R.string.pct_of_title), p, 15.5f, bold = true))

        val pctField = SahlUi.numberField(this, getString(R.string.pct_percent), p).apply { setText(pctOfPercent) }
        val baseField = SahlUi.numberField(this, getString(R.string.pct_base), p).apply { setText(pctOfBase) }
        val inputs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(labeledInput(getString(R.string.pct_percent), pctField), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput(getString(R.string.pct_base), baseField), lp(0, WRAP_CONTENT, 1f, start = dp(this@MainActivity, 10)))
        }
        card.addView(inputs, lp(top = dp(this, 10)))

        val outView = resultValueText(26f, p.accent)
        card.addView(resultRowWithCopy(getString(R.string.pct_result), outView), lp(top = dp(this, 12)))

        fun update() {
            val a = parseDecimal(pctOfPercent)
            val b = parseDecimal(pctOfBase)
            outView.text = if (a != null && b != null) {
                NumeralFormatter.format(PercentageCalculator.percentOf(a, b), numeralStyle)
            } else "—"
        }
        update()
        watch(pctField) { pctOfPercent = it; update() }
        watch(baseField) { pctOfBase = it; update() }
        return card
    }

    private fun buildPercentChangeCard(): View {
        val card = SahlUi.card(this, p, 16)
        card.addView(SahlUi.label(this, getString(R.string.pct_change_title), p, 15.5f, bold = true))

        val fromField = SahlUi.numberField(this, getString(R.string.pct_from), p).apply { setText(chgFrom) }
        val toField = SahlUi.numberField(this, getString(R.string.pct_to), p).apply { setText(chgTo) }
        val inputs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(labeledInput(getString(R.string.pct_from), fromField), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput(getString(R.string.pct_to), toField), lp(0, WRAP_CONTENT, 1f, start = dp(this@MainActivity, 10)))
        }
        card.addView(inputs, lp(top = dp(this, 10)))

        val pctOut = resultValueText(26f, p.accent)
        val deltaOut = resultValueText(15f, p.muted)
        card.addView(resultRowWithCopy(getString(R.string.pct_change_label), pctOut), lp(top = dp(this, 12)))
        card.addView(summaryLine(getString(R.string.pct_delta), deltaOut), lp(top = dp(this, 6)))

        fun update() {
            val a = parseDecimal(chgFrom)
            val b = parseDecimal(chgTo)
            if (a == null || b == null) {
                pctOut.text = "—"
                deltaOut.text = "—"
                return
            }
            val res = PercentageCalculator.percentChange(a, b)
            val sign = if (res.delta > BigDecimal.ZERO) "+" else ""
            deltaOut.text = sign + NumeralFormatter.format(res.delta, numeralStyle)
            pctOut.text = res.percentChange?.let {
                val pSign = if (it > BigDecimal.ZERO) "+" else ""
                pSign + NumeralFormatter.format(it, numeralStyle, maxFractionDigits = 2) + "%"
            } ?: getString(R.string.pct_undefined)
            pctOut.setTextColor(
                when {
                    res.percentChange == null -> p.muted
                    res.percentChange < BigDecimal.ZERO -> p.red
                    else -> p.accent
                },
            )
        }
        update()
        watch(fromField) { chgFrom = it; update() }
        watch(toField) { chgTo = it; update() }
        return card
    }

    private fun buildDiscountVatCard(): View {
        val card = SahlUi.card(this, p, 16)
        card.addView(SahlUi.label(this, getString(R.string.discount_title), p, 15.5f, bold = true))

        val priceField = SahlUi.numberField(this, getString(R.string.original_price), p).apply { setText(discPrice) }
        val discField = SahlUi.numberField(this, getString(R.string.discount_pct), p).apply { setText(discPct) }
        val vatField = SahlUi.numberField(this, getString(R.string.vat_pct), p).apply { setText(vatPct) }

        card.addView(labeledInput(getString(R.string.original_price), priceField), lp(top = dp(this, 10)))
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(labeledInput(getString(R.string.discount_pct), discField), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput(getString(R.string.vat_pct), vatField), lp(0, WRAP_CONTENT, 1f, start = dp(this@MainActivity, 10)))
        }
        card.addView(row2, lp(top = dp(this, 10)))

        val savedOut = resultValueText(14.5f, p.green)
        val subOut = resultValueText(14.5f, p.ink)
        val vatOut = resultValueText(14.5f, p.muted)
        val finalOut = resultValueText(26f, p.accent)

        card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
        card.addView(summaryLine(getString(R.string.discount_amount), savedOut))
        card.addView(summaryLine(getString(R.string.subtotal), subOut), lp(top = dp(this, 5)))
        card.addView(summaryLine(getString(R.string.vat_amount), vatOut), lp(top = dp(this, 5)))
        card.addView(resultRowWithCopy(getString(R.string.final_price), finalOut), lp(top = dp(this, 10)))

        fun update() {
            val price = parseDecimal(discPrice)
            val disc = parseDecimal(discPct) ?: BigDecimal.ZERO
            val vat = parseDecimal(vatPct) ?: BigDecimal.ZERO
            if (price == null) {
                savedOut.text = "—"; subOut.text = "—"; vatOut.text = "—"; finalOut.text = "—"
                return
            }
            val r = PercentageCalculator.discountAndVat(price, disc, vat)
            savedOut.text = "−" + NumeralFormatter.formatMoney(r.discountAmount, numeralStyle)
            subOut.text = NumeralFormatter.formatMoney(r.subtotalAfterDiscount, numeralStyle)
            vatOut.text = "+" + NumeralFormatter.formatMoney(r.vatAmount, numeralStyle)
            finalOut.text = NumeralFormatter.formatMoney(r.finalPrice, numeralStyle)
        }
        update()
        watch(priceField) { discPrice = it; update() }
        watch(discField) { discPct = it; update() }
        watch(vatField) { vatPct = it; update() }
        return card
    }

    private fun labeledInput(label: String, field: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(SahlUi.label(this@MainActivity, label, p, 12f, color = p.muted))
        addView(field, lp(top = dp(this@MainActivity, 4)))
    }

    private fun resultValueText(sizeSp: Float, color: Int) = TextView(this).apply {
        textSize = sizeSp
        setTextColor(color)
        setTypeface(typeface, Typeface.BOLD)
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        textDirection = View.TEXT_DIRECTION_LTR
    }

    private fun summaryLine(label: String, valueView: TextView) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(SahlUi.label(this@MainActivity, label, p, 13.5f, color = p.muted), lp(0, WRAP_CONTENT, 1f))
        addView(valueView)
    }

    private fun resultRowWithCopy(label: String, valueView: TextView) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val left = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(SahlUi.label(this@MainActivity, label, p, 12f, color = p.muted))
            addView(valueView)
        }
        addView(left, lp(0, WRAP_CONTENT, 1f))
        addView(
            SahlUi.iconButton(this@MainActivity, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                haptic(this)
                val t = valueView.text?.toString().orEmpty()
                if (t.isNotEmpty() && t != "—") copyText(t)
            },
        )
    }

    private fun watch(field: android.widget.EditText, onChange: (String) -> Unit) {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { onChange(s?.toString().orEmpty()) }
        })
    }

    // ------------------------------------------------------------------ HISTORY SHEET

    private fun openHistorySheet() {
        val entries = HistoryStore.load(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        lateinit var dialog: android.app.Dialog

        val clearBtn = if (entries.isNotEmpty()) {
            SahlUi.chip(this, getString(R.string.clear), p, selected = false) {
                SahlUi.confirm(
                    this,
                    getString(R.string.history_clear_title),
                    getString(R.string.history_clear_msg),
                    getString(R.string.clear),
                    danger = true,
                ) {
                    HistoryStore.clear(this)
                    dialog.dismiss()
                    openHistorySheet()
                }
            }
        } else null

        if (entries.isEmpty()) {
            col.addView(
                SahlUi.label(this, getString(R.string.history_empty), p, 15f, color = p.muted).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    setPadding(0, dp(this@MainActivity, 28), 0, dp(this@MainActivity, 28))
                },
            )
        } else {
            col.addView(SahlUi.label(this, getString(R.string.history_hint), p, 12.5f, color = p.muted).apply {
                setPadding(dp(this@MainActivity, 4), 0, dp(this@MainActivity, 4), dp(this@MainActivity, 8))
            })
            entries.forEachIndexed { idx, entry ->
                val item = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 10), dp(this@MainActivity, 8), dp(this@MainActivity, 10))
                    background = SahlUi.ripple(SahlUi.shape(p.surfaceAlt, dp(this@MainActivity, 14), dp(this@MainActivity, 1), p.ring), p.gold, dp(this@MainActivity, 14))
                    val textCol = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(
                            TextView(this@MainActivity).apply {
                                text = NumeralFormatter.formatExpression(entry.expression, numeralStyle)
                                textSize = 14f
                                setTextColor(p.muted)
                                layoutDirection = View.LAYOUT_DIRECTION_LTR
                                textDirection = View.TEXT_DIRECTION_LTR
                            },
                        )
                        addView(
                            TextView(this@MainActivity).apply {
                                text = "= " + NumeralFormatter.localizeDigits(entry.result, numeralStyle)
                                textSize = 19f
                                setTextColor(p.accent)
                                setTypeface(typeface, Typeface.BOLD)
                                layoutDirection = View.LAYOUT_DIRECTION_LTR
                                textDirection = View.TEXT_DIRECTION_LTR
                            },
                            lp(top = dp(this@MainActivity, 2)),
                        )
                    }
                    addView(textCol, lp(0, WRAP_CONTENT, 1f))
                    addView(
                        SahlUi.iconButton(this@MainActivity, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                            haptic(this)
                            copyText(NumeralFormatter.localizeDigits(entry.result, numeralStyle))
                        },
                    )
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        haptic(this)
                        expression = entry.expression
                        justEvaluated = false
                        activeTab = Tab.CALC
                        dialog.dismiss()
                        renderTabBar()
                        renderActiveTab()
                    }
                    setOnLongClickListener {
                        HistoryStore.removeAt(this@MainActivity, idx)
                        dialog.dismiss()
                        openHistorySheet()
                        true
                    }
                }
                col.addView(item, lp(top = if (idx > 0) dp(this, 8) else 0))
            }
        }

        dialog = SahlUi.bottomSheet(this, getString(R.string.history), col, headerAction = clearBtn)
    }

    // ------------------------------------------------------------------ SETTINGS SHEET

    private fun openSettingsSheet() {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        lateinit var sheet: android.app.Dialog

        col.addView(
            SahlUi.sheetRow(
                this,
                p,
                getString(R.string.numeral_style),
                R.drawable.ic_calc,
                trailing = if (numeralStyle == NumeralStyle.EASTERN) "١٢٣" else "123",
            ) {
                sheet.dismiss()
                SahlUi.optionsSheet(
                    this,
                    getString(R.string.numeral_style),
                    listOf(
                        SahlUi.Option(getString(R.string.numerals_western), selected = numeralStyle == NumeralStyle.WESTERN) {
                            SahlUi.setNumeralStyle(this, NumeralStyle.WESTERN)
                            recreate()
                        },
                        SahlUi.Option(getString(R.string.numerals_eastern), selected = numeralStyle == NumeralStyle.EASTERN) {
                            SahlUi.setNumeralStyle(this, NumeralStyle.EASTERN)
                            recreate()
                        },
                    ),
                )
            },
        )

        val currentLang = SahlUi.langPref(this)
        col.addView(
            SahlUi.sheetRow(
                this,
                p,
                getString(R.string.language),
                R.drawable.ic_language,
                trailing = when (currentLang) {
                    "ar" -> getString(R.string.lang_ar)
                    "en" -> getString(R.string.lang_en)
                    else -> getString(R.string.lang_system)
                },
            ) {
                sheet.dismiss()
                SahlUi.optionsSheet(
                    this,
                    getString(R.string.language),
                    listOf(
                        SahlUi.Option(getString(R.string.lang_system), selected = currentLang == "system") {
                            SahlUi.setLangPref(this, "system"); recreate()
                        },
                        SahlUi.Option(getString(R.string.lang_en), selected = currentLang == "en") {
                            SahlUi.setLangPref(this, "en"); recreate()
                        },
                        SahlUi.Option(getString(R.string.lang_ar), selected = currentLang == "ar") {
                            SahlUi.setLangPref(this, "ar"); recreate()
                        },
                    ),
                )
            },
        )

        val currentTheme = SahlUi.themePref(this)
        col.addView(
            SahlUi.sheetRow(
                this,
                p,
                getString(R.string.theme),
                if (p.dark) R.drawable.ic_moon else R.drawable.ic_sun,
                trailing = when (currentTheme) {
                    "light" -> getString(R.string.theme_light)
                    "system" -> getString(R.string.theme_system)
                    else -> getString(R.string.theme_dark)
                },
            ) {
                sheet.dismiss()
                SahlUi.optionsSheet(
                    this,
                    getString(R.string.theme),
                    listOf(
                        SahlUi.Option(getString(R.string.theme_dark), R.drawable.ic_moon, selected = currentTheme == "dark") {
                            SahlUi.setThemePref(this, "dark"); recreate()
                        },
                        SahlUi.Option(getString(R.string.theme_light), R.drawable.ic_sun, selected = currentTheme == "light") {
                            SahlUi.setThemePref(this, "light"); recreate()
                        },
                        SahlUi.Option(getString(R.string.theme_system), selected = currentTheme == "system") {
                            SahlUi.setThemePref(this, "system"); recreate()
                        },
                    ),
                )
            },
        )

        col.addView(
            SahlUi.toggleRow(this, p, getString(R.string.haptics), R.drawable.ic_check, haptics) {
                haptics = !haptics
                SahlUi.setHapticsEnabled(this, haptics)
                sheet.dismiss()
                openSettingsSheet()
            },
        )

        col.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 6), bottom = dp(this, 6)))

        col.addView(
            SahlUi.sheetRow(
                this,
                p,
                getString(R.string.check_updates),
                R.drawable.ic_download,
                trailing = getString(R.string.version_fmt, BuildConfig.VERSION_NAME),
            ) {
                sheet.dismiss()
                Updater.openReleasesPage(this)
            },
        )

        sheet = SahlUi.bottomSheet(this, getString(R.string.settings), col)
    }

    // ------------------------------------------------------------------ HELPERS

    private fun parseDecimal(raw: String): BigDecimal? {
        val clean = NumeralFormatter.toAsciiDigits(raw).replace(",", "").trim()
        if (clean.isEmpty() || clean == "-" || clean == ".") return null
        return runCatching { BigDecimal(clean) }.getOrNull()
    }

    private fun copyText(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
        Toast.makeText(this, getString(R.string.copied), Toast.LENGTH_SHORT).show()
    }

    private fun haptic(view: View) {
        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
}
