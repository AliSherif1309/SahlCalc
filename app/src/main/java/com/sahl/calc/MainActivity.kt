package com.sahl.calc

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.DatePicker
import android.widget.EditText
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

/**
 * SahlCalc v0.2.0: pure-platform Arabic/English Emerald & Gold flagship calculator with:
 * 1) Basic + expandable Scientific BigDecimal calculator with Memory row (MC/MR/M+/M-) & inline cursor editing
 * 2) Offline-cached Live Currency Converter (open.er-api.com, 150+ currencies, pinned QAR/EGP/USD/SAR/AED/EUR/GBP)
 * 3) Offline Unit Converter across 11 categories (incl. Pressure, Flow Rate, Power, Energy) + pinned favorites
 * 4) Smart Everyday & Engineering Tools (Date & Duration, Bill Split & Tip, Loan Estimator, Percent & Discount/VAT)
 */
class MainActivity : Activity() {

    private enum class Tab { CALC, CURRENCY, CONVERT, TOOLS }
    private enum class ToolsFilter { ALL, DATE, TIP, LOAN, PERCENT }

    private lateinit var p: SahlUi.Palette
    private var numeralStyle = NumeralStyle.WESTERN
    private var angleUnit = AngleUnit.DEG
    private var sciOpen = false
    private var haptics = true
    private var activeTab = Tab.CALC
    private var toolsFilter = ToolsFilter.ALL

    // Calculator state
    private var expression = ""
    private var justEvaluated = false
    private lateinit var memory: CalculatorMemory
    private var exprEdit: EditText? = null
    private var previewView: TextView? = null
    private var sciContainer: LinearLayout? = null
    private var sciToggleChip: TextView? = null
    private var angleChip: TextView? = null
    private var memBadgeChip: TextView? = null
    private var memRecallKey: TextView? = null
    private var displayCardView: LinearLayout? = null
    private var basicKeyRows: List<LinearLayout> = emptyList()

    // Currency state
    private var currencySnapshot = CurrencyEngine.resolveSnapshot(null, 0L)
    private var currFrom = "USD"
    private var currTo = "EGP"
    private var currAmountText = "100"
    private var currRefreshing = false
    private var currAutoRefreshAttempted = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val netExecutor = Executors.newSingleThreadExecutor()

    // Converter state
    private var convCategory = UnitCategory.LENGTH
    private var convFromIndex = 2 // m
    private var convToIndex = 3   // km
    private var convInputText = "1"

    // Everyday tools state
    private var dateModeAdd = false
    private var dateStart: LocalDate = LocalDate.now()
    private var dateEnd: LocalDate = LocalDate.now().plusDays(30)
    private var dateBase: LocalDate = LocalDate.now()
    private var dateOffsetText = "30"

    private var billTotalText = "200"
    private var billTipPctText = "15"
    private var billPeople = 2

    private var loanPrincipalText = "50000"
    private var loanRateText = "8.5"
    private var loanMonthsText = "36"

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
        memory = MemoryStore.load(this)
        currencySnapshot = CurrencyCacheStore.load(this)
        currFrom = CurrencyCacheStore.fromCode(this)
        currTo = CurrencyCacheStore.toCode(this)

        savedInstanceState?.let {
            expression = it.getString("expr", "")
            justEvaluated = it.getBoolean("just_eval", false)
            activeTab = Tab.entries.getOrElse(it.getInt("tab", 0)) { Tab.CALC }
            toolsFilter = ToolsFilter.entries.getOrElse(it.getInt("tools_filter", 0)) { ToolsFilter.ALL }
            convCategory = UnitCategory.entries.getOrElse(it.getInt("conv_cat", 0)) { UnitCategory.LENGTH }
            convFromIndex = it.getInt("conv_from", 0).coerceIn(0, convCategory.units.lastIndex)
            convToIndex = it.getInt("conv_to", 1).coerceIn(0, convCategory.units.lastIndex)
            convInputText = it.getString("conv_val", "1")
            currAmountText = it.getString("curr_amt", "100")
            dateModeAdd = it.getBoolean("date_mode_add", false)
            dateOffsetText = it.getString("date_offset", "30")
            it.getString("date_start")?.let { s -> runCatching { dateStart = LocalDate.parse(s) } }
            it.getString("date_end")?.let { s -> runCatching { dateEnd = LocalDate.parse(s) } }
            it.getString("date_base")?.let { s -> runCatching { dateBase = LocalDate.parse(s) } }
            billTotalText = it.getString("bill_total", "200")
            billTipPctText = it.getString("bill_tip", "15")
            billPeople = it.getInt("bill_people", 2).coerceAtLeast(1)
            loanPrincipalText = it.getString("loan_p", "50000")
            loanRateText = it.getString("loan_r", "8.5")
            loanMonthsText = it.getString("loan_m", "36")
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

    override fun onDestroy() {
        netExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("expr", expression)
        outState.putBoolean("just_eval", justEvaluated)
        outState.putInt("tab", activeTab.ordinal)
        outState.putInt("tools_filter", toolsFilter.ordinal)
        outState.putInt("conv_cat", convCategory.ordinal)
        outState.putInt("conv_from", convFromIndex)
        outState.putInt("conv_to", convToIndex)
        outState.putString("conv_val", convInputText)
        outState.putString("curr_amt", currAmountText)
        outState.putBoolean("date_mode_add", dateModeAdd)
        outState.putString("date_offset", dateOffsetText)
        outState.putString("date_start", dateStart.toString())
        outState.putString("date_end", dateEnd.toString())
        outState.putString("date_base", dateBase.toString())
        outState.putString("bill_total", billTotalText)
        outState.putString("bill_tip", billTipPctText)
        outState.putInt("bill_people", billPeople)
        outState.putString("loan_p", loanPrincipalText)
        outState.putString("loan_r", loanRateText)
        outState.putString("loan_m", loanMonthsText)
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
        brand.addView(View(this).apply { background = SahlUi.oval(p.gold) }, lp(dp(this, 8), dp(this, 8), end = dp(this, 8)))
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

        // Bottom 4-tab navigation bar
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(p.surface)
            setPadding(dp(this@MainActivity, 6), dp(this@MainActivity, 6), dp(this@MainActivity, 6), dp(this@MainActivity, 8))
        }
        root.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1)))
        root.addView(tabBar, lp(MATCH_PARENT, WRAP_CONTENT))

        setContentView(root)
        renderTabBar()
        renderActiveTab()
    }

    private fun renderTabBar() {
        tabBar.removeAllViews()
        val tabs = listOf(
            Triple(Tab.CALC, R.string.tab_calc, R.drawable.ic_calc),
            Triple(Tab.CURRENCY, R.string.tab_currency, R.drawable.ic_currency),
            Triple(Tab.CONVERT, R.string.tab_convert, R.drawable.ic_convert),
            Triple(Tab.TOOLS, R.string.tab_tools, R.drawable.ic_tools),
        )
        tabs.forEach { (tab, labelRes, iconRes) ->
            val selected = tab == activeTab
            val tint = if (selected) p.accent else p.muted
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(this@MainActivity, 4), dp(this@MainActivity, 6), dp(this@MainActivity, 4), dp(this@MainActivity, 5))
                background = SahlUi.ripple(
                    if (selected) SahlUi.shape(p.accentSoft, dp(this@MainActivity, 14)) else null,
                    p.gold,
                    dp(this@MainActivity, 14),
                )
                addView(SahlUi.icon(this@MainActivity, iconRes, tint, 21))
                addView(
                    SahlUi.label(this@MainActivity, getString(labelRes), p, 11f, bold = selected, color = tint).apply {
                        gravity = Gravity.CENTER
                        textAlignment = View.TEXT_ALIGNMENT_CENTER
                        maxLines = 1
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
            Tab.CURRENCY -> buildCurrencyTab()
            Tab.CONVERT -> buildConverterTab()
            Tab.TOOLS -> buildToolsTab()
        }
        contentFrame.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    // ------------------------------------------------------------------ TAB 1: PRO CALCULATOR

    private fun buildCalculatorTab(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 4), dp(this@MainActivity, 14), dp(this@MainActivity, 8))
        }

        // Display card: modeRow pinned firmly at top padding with zero clipping
        val displayCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            minimumHeight = dp(this@MainActivity, if (sciOpen) 118 else 140)
            background = SahlUi.shape(p.surface, dp(this@MainActivity, 22), dp(this@MainActivity, 1), p.ring)
            setPadding(dp(this@MainActivity, 16), dp(this@MainActivity, 10), dp(this@MainActivity, 14), dp(this@MainActivity, 10))
        }.also { displayCardView = it }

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
            updateDisplay(keepCursor = true)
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
            updateDisplay(keepCursor = true)
        }.apply {
            visibility = if (sciOpen) View.VISIBLE else View.GONE
        }.also { angleChip = it }

        val memBadge = SahlUi.chip(this, "", p, selected = true) {
            haptic(displayCard)
            memoryRecall()
        }.apply {
            visibility = if (memory.hasValue) View.VISIBLE else View.GONE
            setOnLongClickListener {
                memoryClear()
                true
            }
        }.also { memBadgeChip = it }

        val copyBtn = SahlUi.iconButton(this, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
            haptic(displayCard)
            val target = currentCopyValue()
            if (target.isNotEmpty()) copyText(target)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(this@MainActivity, 36), dp(this@MainActivity, 36))
        }

        val modeScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val modeLeft = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(sciChip)
            addView(degChip, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@MainActivity, 6)))
            addView(memBadge, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@MainActivity, 6)))
        }
        modeScroll.addView(modeLeft)

        modeRow.addView(modeScroll, lp(0, WRAP_CONTENT, 1f))
        modeRow.addView(copyBtn, lp(dp(this, 36), dp(this, 36), start = dp(this, 4)))
        displayCard.addView(modeRow, lp(MATCH_PARENT, WRAP_CONTENT))

        // Flexible spacer pushes expression & preview to bottom while keeping modeRow unclipped at top
        displayCard.addView(View(this), lp(MATCH_PARENT, 0, 1f))

        // Inline cursor-editable expression field (tap any digit to edit without soft keyboard!)
        exprEdit = EditText(this).apply {
            hint = NumeralFormatter.digitLabel(0, numeralStyle)
            setHintTextColor(p.muted)
            setTextColor(p.ink)
            textSize = if (sciOpen) 30f else 36f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            background = null
            setPadding(dp(this@MainActivity, 2), 0, dp(this@MainActivity, 2), 0)
            includeFontPadding = false
            isSingleLine = true
            setHorizontallyScrolling(true)
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
            showSoftInputOnFocus = false
            isCursorVisible = true
            isFocusable = true
            isFocusableInTouchMode = true
            isLongClickable = true
        }
        displayCard.addView(exprEdit, lp(MATCH_PARENT, WRAP_CONTENT, top = dp(this, 2)))

        // Live preview result (tap to commit immediately)
        previewView = TextView(this).apply {
            textSize = 19f
            setTextColor(p.muted)
            includeFontPadding = false
            gravity = Gravity.END
            maxLines = 1
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
            minHeight = dp(this@MainActivity, 24)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (previewView?.text?.isNotEmpty() == true && !justEvaluated) {
                    haptic(this)
                    commitEvaluation()
                }
            }
        }
        displayCard.addView(previewView, lp(MATCH_PARENT, WRAP_CONTENT, top = dp(this, 2)))

        col.addView(displayCard, lp(MATCH_PARENT, 0, 1f, bottom = dp(this, if (sciOpen) 6 else 10)))

        // Expandable Scientific + Memory pad
        val sciPad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (sciOpen) View.VISIBLE else View.GONE
        }.also { sciContainer = it }

        val memRowKeys = listOf(
            KeySpec("MC", KeyStyle.SCI) { memoryClear() },
            KeySpec("MR", KeyStyle.SCI) { memoryRecall() },
            KeySpec("M+", KeyStyle.SCI) { memoryAdd(negate = false) },
            KeySpec("M−", KeyStyle.SCI) { memoryAdd(negate = true) },
        )
        val memRowView = buildKeyRow(memRowKeys, 34)
        memRecallKey = memRowView.getChildAt(1) as? TextView
        sciPad.addView(memRowView)

        val sciRow1 = listOf("sin" to "sin(", "cos" to "cos(", "tan" to "tan(", "log" to "log(", "ln" to "ln(")
        val sciRow2 = listOf("(" to "(", ")" to ")", "√" to "√(", "xʸ" to "^", "π" to "π", "e" to "e")
        sciPad.addView(buildKeyRow(sciRow1.map { (lbl, ins) -> KeySpec(lbl, KeyStyle.SCI) { insertAtCursor(ins) } }, 36), lp(top = dp(this, 4)))
        sciPad.addView(buildKeyRow(sciRow2.map { (lbl, ins) -> KeySpec(lbl, KeyStyle.SCI) { insertAtCursor(ins) } }, 36), lp(top = dp(this, 4)))
        col.addView(sciPad, lp(MATCH_PARENT, WRAP_CONTENT, bottom = dp(this, 5)))

        // Basic 4x5 keypad (always LTR so digits read 7-8-9 naturally)
        val keypad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val d = { n: Int -> NumeralFormatter.digitLabel(n, numeralStyle) }
        val rows = listOf(
            listOf(
                KeySpec("AC", KeyStyle.CLEAR) { clearAll() },
                KeySpec("(", KeyStyle.OP) { insertAtCursor("(") },
                KeySpec("%", KeyStyle.OP) { insertAtCursor("%") },
                KeySpec("÷", KeyStyle.OP) { insertOperator("÷") },
            ),
            listOf(
                KeySpec(d(7), KeyStyle.NUM) { insertDigit("7") },
                KeySpec(d(8), KeyStyle.NUM) { insertDigit("8") },
                KeySpec(d(9), KeyStyle.NUM) { insertDigit("9") },
                KeySpec("×", KeyStyle.OP) { insertOperator("×") },
            ),
            listOf(
                KeySpec(d(4), KeyStyle.NUM) { insertDigit("4") },
                KeySpec(d(5), KeyStyle.NUM) { insertDigit("5") },
                KeySpec(d(6), KeyStyle.NUM) { insertDigit("6") },
                KeySpec("−", KeyStyle.OP) { insertOperator("−") },
            ),
            listOf(
                KeySpec(d(1), KeyStyle.NUM) { insertDigit("1") },
                KeySpec(d(2), KeyStyle.NUM) { insertDigit("2") },
                KeySpec(d(3), KeyStyle.NUM) { insertDigit("3") },
                KeySpec("+", KeyStyle.OP) { insertOperator("+") },
            ),
            listOf(
                KeySpec(d(0), KeyStyle.NUM) { insertDigit("0") },
                KeySpec(".", KeyStyle.NUM) { insertDot() },
                KeySpec("⌫", KeyStyle.BACKSPACE, iconRes = R.drawable.ic_backspace) { backspaceAtCursor() },
                KeySpec("=", KeyStyle.EQUALS) { commitEvaluation() },
            ),
        )
        val rowHeightDp = if (sciOpen) 44 else 58
        val rowGapDp = if (sciOpen) 5 else 7
        val createdRows = mutableListOf<LinearLayout>()
        rows.forEachIndexed { idx, rowKeys ->
            val r = buildKeyRow(rowKeys, rowHeightDp)
            createdRows.add(r)
            keypad.addView(r, lp(top = if (idx > 0) dp(this, rowGapDp) else 0))
        }
        basicKeyRows = createdRows
        col.addView(keypad)

        updateMemoryBadge()
        updateDisplay(targetCursor = expression.length)
        return col
    }

    private fun applyCalculatorDensity() {
        val rowHeightPx = dp(this, if (sciOpen) 44 else 58)
        val rowGapPx = dp(this, if (sciOpen) 5 else 7)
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
            dc.minimumHeight = dp(this, if (sciOpen) 118 else 140)
            (dc.layoutParams as? LinearLayout.LayoutParams)?.apply {
                bottomMargin = dp(this@MainActivity, if (sciOpen) 6 else 10)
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
            val r = dp(this, if (k.style == KeyStyle.SCI) 12 else 17)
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
                    imageTintList = ColorStateList.valueOf(fg)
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
                        KeyStyle.SCI -> 13.5f
                        KeyStyle.OP, KeyStyle.EQUALS -> 22f
                        KeyStyle.CLEAR -> 16f
                        else -> 22f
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
            row.addView(keyView, lp(0, dp(this, heightDp), 1f, start = if (i > 0) dp(this, 6) else 0))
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

    private fun currentSelection(): Pair<Int, Int> {
        val et = exprEdit ?: return expression.length to expression.length
        val s = et.selectionStart.takeIf { it >= 0 } ?: expression.length
        val e = et.selectionEnd.takeIf { it >= 0 } ?: s
        val start = minOf(s, e).coerceIn(0, expression.length)
        val end = maxOf(s, e).coerceIn(0, expression.length)
        return start to end
    }

    private fun insertDigit(d: String) {
        if (justEvaluated) {
            expression = d
            justEvaluated = false
            updateDisplay(targetCursor = expression.length)
            return
        }
        val (s, e) = currentSelection()
        expression = expression.replaceRange(s, e, d)
        updateDisplay(targetCursor = s + d.length)
    }

    private fun insertDot() {
        if (justEvaluated) {
            expression = "0."
            justEvaluated = false
            updateDisplay(targetCursor = expression.length)
            return
        }
        val (s, e) = currentSelection()
        val before = expression.substring(0, s)
        val tail = before.takeLastWhile { it.isDigit() || it == '.' }
        val afterHead = expression.substring(e).takeWhile { it.isDigit() || it == '.' }
        if (tail.contains('.') || afterHead.contains('.')) return
        val ins = if (tail.isEmpty()) "0." else "."
        expression = expression.replaceRange(s, e, ins)
        updateDisplay(targetCursor = s + ins.length)
    }

    private fun insertOperator(op: String) {
        justEvaluated = false
        val (s, e) = currentSelection()
        if (expression.isEmpty()) {
            if (op == "−") {
                expression = op
                updateDisplay(targetCursor = 1)
            }
            return
        }
        if (s == e && s > 0 && expression[s - 1] in charArrayOf('+', '−', '×', '÷', '^')) {
            expression = expression.replaceRange(s - 1, s, op)
            updateDisplay(targetCursor = s)
        } else {
            expression = expression.replaceRange(s, e, op)
            updateDisplay(targetCursor = s + op.length)
        }
    }

    private fun insertAtCursor(token: String) {
        if (justEvaluated && (token == "π" || token == "e" || token.endsWith("("))) {
            expression = token
            justEvaluated = false
            updateDisplay(targetCursor = expression.length)
            return
        }
        justEvaluated = false
        val (s, e) = currentSelection()
        expression = expression.replaceRange(s, e, token)
        updateDisplay(targetCursor = s + token.length)
    }

    private fun backspaceAtCursor() {
        justEvaluated = false
        if (expression.isEmpty()) return
        val (s, e) = currentSelection()
        if (s != e) {
            expression = expression.removeRange(s, e)
            updateDisplay(targetCursor = s)
            return
        }
        if (s == 0) return
        val before = expression.substring(0, s)
        val funcSuffixes = listOf("sin(", "cos(", "tan(", "log(", "ln(", "√(")
        val match = funcSuffixes.firstOrNull { before.endsWith(it) }
        val dropLen = match?.length ?: 1
        expression = expression.removeRange(s - dropLen, s)
        updateDisplay(targetCursor = s - dropLen)
    }

    private fun clearAll() {
        expression = ""
        justEvaluated = false
        updateDisplay(targetCursor = 0)
    }

    private fun memoryClear() {
        memory.clear()
        MemoryStore.save(this, memory)
        updateMemoryBadge()
        Toast.makeText(this, getString(R.string.mem_cleared), Toast.LENGTH_SHORT).show()
    }

    private fun memoryRecall() {
        val v = memory.recall()
        if (v == null) {
            Toast.makeText(this, getString(R.string.mem_empty), Toast.LENGTH_SHORT).show()
            return
        }
        val raw = NumeralFormatter.format(v, NumeralStyle.WESTERN, grouping = false).replace('−', '-')
        if (justEvaluated) {
            expression = raw
            justEvaluated = false
            updateDisplay(targetCursor = expression.length)
        } else {
            insertAtCursor(raw)
        }
    }

    private fun memoryAdd(negate: Boolean) {
        val currentVal = when {
            expression.isBlank() -> return
            else -> when (val res = ExpressionEvaluator.evaluate(expression, angleUnit)) {
                is EvalResult.Ok -> res.value
                is EvalResult.Error -> return
            }
        }
        if (negate) memory.subtract(currentVal) else memory.add(currentVal)
        MemoryStore.save(this, memory)
        updateMemoryBadge()
        Toast.makeText(
            this,
            getString(if (negate) R.string.mem_subtracted else R.string.mem_saved),
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun updateMemoryBadge() {
        val badge = memBadgeChip
        if (memory.hasValue) {
            val formatted = NumeralFormatter.format(memory.value, numeralStyle, grouping = true, maxFractionDigits = 4)
            badge?.text = getString(R.string.mem_badge_fmt, formatted)
            badge?.visibility = View.VISIBLE
            memRecallKey?.setTextColor(p.gold)
            memRecallKey?.setTypeface(memRecallKey?.typeface, Typeface.BOLD)
            memRecallKey?.background = SahlUi.ripple(
                SahlUi.shape(p.accentSoft, dp(this, 12), dp(this, 1), p.gold),
                p.gold,
                dp(this, 12),
            )
        } else {
            badge?.visibility = View.GONE
            memRecallKey?.setTextColor(p.muted)
            memRecallKey?.setTypeface(memRecallKey?.typeface, Typeface.NORMAL)
            memRecallKey?.background = SahlUi.ripple(
                SahlUi.shape(p.keySci, dp(this, 12), dp(this, 1), p.ring),
                p.gold,
                dp(this, 12),
            )
        }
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
                exprEdit?.setText(displayFormatted)
                exprEdit?.setTextColor(p.ink)
                exprEdit?.textSize = fitExprSize(displayFormatted.length)
                exprEdit?.setSelection(displayFormatted.length)
                previewView?.text = ""
            }
            is EvalResult.Error -> {
                previewView?.setTextColor(p.red)
                previewView?.text = errorMessage(res.kind)
            }
        }
    }

    private fun updateDisplay(targetCursor: Int? = null, keepCursor: Boolean = false) {
        val shownExpr = NumeralFormatter.formatExpression(expression, numeralStyle)
        val prevCursor = if (keepCursor) currentSelection().first else (targetCursor ?: shownExpr.length)
        exprEdit?.let { et ->
            if (et.text?.toString() != shownExpr) {
                et.setText(shownExpr)
            }
            et.hint = NumeralFormatter.digitLabel(0, numeralStyle)
            et.setTextColor(p.ink)
            et.textSize = fitExprSize(shownExpr.length.coerceAtLeast(1))
            val safePos = prevCursor.coerceIn(0, shownExpr.length)
            runCatching { et.setSelection(safePos) }
        }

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
    }

    private fun fitExprSize(len: Int): Float = if (sciOpen) {
        when {
            len <= 10 -> 30f
            len <= 14 -> 25f
            len <= 20 -> 21f
            else -> 18f
        }
    } else {
        when {
            len <= 10 -> 36f
            len <= 14 -> 30f
            len <= 20 -> 24f
            else -> 20f
        }
    }

    private fun currentCopyValue(): String {
        val preview = previewView?.text?.toString()?.removePrefix("= ")?.trim().orEmpty()
        if (preview.isNotEmpty() && !preview.startsWith(getString(R.string.err_div_zero))) return preview
        return exprEdit?.text?.toString().orEmpty()
    }

    private fun errorMessage(kind: CalcError): String = when (kind) {
        CalcError.DIVIDE_BY_ZERO -> getString(R.string.err_div_zero)
        CalcError.INVALID_DOMAIN -> getString(R.string.err_domain)
        CalcError.SYNTAX_ERROR -> getString(R.string.err_syntax)
        CalcError.OVERFLOW -> getString(R.string.err_overflow)
    }

    // ------------------------------------------------------------------ TAB 2: CURRENCY CONVERTER

    private fun buildCurrencyTab(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 8), dp(this@MainActivity, 14), dp(this@MainActivity, 20))
        }

        // Auto-refresh once per session if no live cache or stale (> 6h)
        val isStale = !currencySnapshot.isLiveCache ||
            (System.currentTimeMillis() - currencySnapshot.cachedAtMs) > 6L * 3600_000L
        if (isStale && !currAutoRefreshAttempted && !currRefreshing) {
            currAutoRefreshAttempted = true
            mainHandler.post { if (!isFinishing && !isDestroyed) refreshCurrencyRates(silent = true) }
        }

        // Status + Refresh bar
        val statusBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val statusDot = View(this).apply {
            background = SahlUi.oval(if (currencySnapshot.isLiveCache) p.accent else p.gold)
        }
        val statusText = when {
            currRefreshing -> getString(R.string.currency_updating)
            currencySnapshot.isLiveCache -> getString(R.string.currency_updated_fmt, formatAge(currencySnapshot.cachedAtMs))
            else -> getString(R.string.currency_offline_est)
        }
        statusBar.addView(statusDot, lp(dp(this, 8), dp(this, 8), end = dp(this, 8)))
        statusBar.addView(SahlUi.label(this, statusText, p, 12.5f, color = p.muted), lp(0, WRAP_CONTENT, 1f))
        statusBar.addView(
            SahlUi.iconButton(this, R.drawable.ic_refresh, getString(R.string.currency_refresh), p, tint = p.accent) {
                haptic(statusBar)
                refreshCurrencyRates(silent = false)
            },
        )
        col.addView(statusBar, lp(bottom = dp(this, 8)))

        // Main conversion card
        val mainCard = SahlUi.card(this, p, 16)
        val amountField = SahlUi.numberField(this, getString(R.string.currency_amount), p).apply {
            setText(currAmountText)
            setSelection(text.length)
        }
        mainCard.addView(SahlUi.label(this, getString(R.string.currency_amount), p, 12.5f, color = p.muted))
        mainCard.addView(amountField, lp(top = dp(this, 6)))

        // Quick amount chips
        val amtValues = listOf("10", "50", "100", "500", "1000")
        val amtChips = mutableListOf<TextView>()
        val amtScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val amtRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun syncAmtChips(current: String) {
            val clean = NumeralFormatter.toAsciiDigits(current).replace(",", "").trim()
            amtValues.forEachIndexed { i, amt -> updateChipStyle(amtChips[i], clean == amt) }
        }
        amtValues.forEachIndexed { i, amt ->
            val chip = SahlUi.chip(this, NumeralFormatter.localizeDigits(amt, numeralStyle), p, selected = currAmountText == amt) {
                haptic(amtRow)
                currAmountText = amt
                amountField.setText(amt)
                amountField.setSelection(amt.length)
                syncAmtChips(amt)
            }
            amtChips.add(chip)
            amtRow.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (i > 0) dp(this, 6) else 0))
        }
        amtScroll.addView(amtRow)
        mainCard.addView(amtScroll, lp(top = dp(this, 10)))

        // From / Swap / To selectors
        val selectors = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val fromBtn = currencyPickerButton(getString(R.string.currency_from), currFrom) {
            openCurrencyPickerSheet(getString(R.string.currency_from), currFrom) { picked ->
                currFrom = picked
                CurrencyCacheStore.savePair(this, currFrom, currTo)
                renderActiveTab()
            }
        }
        val swapBtn = SahlUi.iconButton(this, R.drawable.ic_swap, getString(R.string.currency_swap), p, tint = p.accent) {
            haptic(mainCard)
            val tmp = currFrom
            currFrom = currTo
            currTo = tmp
            CurrencyCacheStore.savePair(this, currFrom, currTo)
            renderActiveTab()
        }
        val toBtn = currencyPickerButton(getString(R.string.currency_to), currTo) {
            openCurrencyPickerSheet(getString(R.string.currency_to), currTo) { picked ->
                currTo = picked
                CurrencyCacheStore.savePair(this, currFrom, currTo)
                renderActiveTab()
            }
        }
        selectors.addView(fromBtn, lp(0, WRAP_CONTENT, 1f))
        selectors.addView(swapBtn, lp(dp(this, 42), dp(this, 42), start = dp(this, 6), end = dp(this, 6)))
        selectors.addView(toBtn, lp(0, WRAP_CONTENT, 1f))
        mainCard.addView(selectors, lp(top = dp(this, 12)))

        mainCard.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 14), bottom = dp(this, 10)))

        val resultValueView = resultValueText(30f, p.accent)
        val unitRateView = SahlUi.label(this, "", p, 12.5f, color = p.muted).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
        }
        val resultRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val left = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(resultValueView)
                addView(unitRateView, lp(top = dp(this@MainActivity, 2)))
            }
            addView(left, lp(0, WRAP_CONTENT, 1f))
            addView(
                SahlUi.iconButton(this@MainActivity, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                    haptic(mainCard)
                    val t = resultValueView.text?.toString().orEmpty()
                    if (t.isNotEmpty() && t != "—") copyText(t)
                },
            )
        }
        mainCard.addView(resultRow)
        col.addView(mainCard)

        // Pinned currencies board (QAR, EGP, USD, SAR, AED, EUR, GBP)
        val boardCard = SahlUi.card(this, p, 14)
        boardCard.addView(SahlUi.label(this, getString(R.string.currency_pinned_board), p, 13f, bold = true, color = p.muted))
        val boardList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        boardCard.addView(boardList, lp(top = dp(this, 8)))
        col.addView(boardCard, lp(top = dp(this, 12)))

        val ar = SahlUi.isArabic(this)
        fun refreshOutputs(raw: String) {
            val amount = parseDecimal(raw)
            val oneUnit = CurrencyEngine.convert(BigDecimal.ONE, currFrom, currTo, currencySnapshot.rates)
            unitRateView.text = if (oneUnit != null) {
                getString(
                    R.string.currency_rate_fmt,
                    currFrom,
                    NumeralFormatter.format(oneUnit, numeralStyle, grouping = true, maxFractionDigits = 4),
                    currTo,
                )
            } else ""

            if (amount == null) {
                resultValueView.text = "—"
                boardList.removeAllViews()
                return
            }
            val converted = CurrencyEngine.convert(amount, currFrom, currTo, currencySnapshot.rates)
            resultValueView.text = if (converted != null) {
                "${NumeralFormatter.formatMoney(converted, numeralStyle)} $currTo"
            } else "—"

            boardList.removeAllViews()
            CurrencyEngine.PINNED_DEFAULTS.forEachIndexed { idx, code ->
                val v = CurrencyEngine.convert(amount, currFrom, code, currencySnapshot.rates) ?: return@forEachIndexed
                val isTarget = code == currTo
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(this@MainActivity, 6), dp(this@MainActivity, 9), dp(this@MainActivity, 6), dp(this@MainActivity, 9))
                    background = SahlUi.ripple(
                        if (isTarget) SahlUi.shape(p.accentSoft, dp(this@MainActivity, 10)) else null,
                        p.gold,
                        dp(this@MainActivity, 10),
                    )
                    val nameCol = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(SahlUi.label(this@MainActivity, code, p, 14.5f, bold = true, color = if (isTarget) p.accent else p.ink))
                        addView(SahlUi.label(this@MainActivity, CurrencyEngine.currencyName(code, ar), p, 11.5f, color = p.muted))
                    }
                    addView(nameCol, lp(0, WRAP_CONTENT, 1f))
                    addView(
                        TextView(this@MainActivity).apply {
                            text = NumeralFormatter.formatMoney(v, numeralStyle)
                            textSize = 15.5f
                            setTextColor(if (isTarget) p.accent else p.ink)
                            setTypeface(typeface, if (isTarget) Typeface.BOLD else Typeface.NORMAL)
                            layoutDirection = View.LAYOUT_DIRECTION_LTR
                            textDirection = View.TEXT_DIRECTION_LTR
                        },
                    )
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        haptic(this)
                        currTo = code
                        CurrencyCacheStore.savePair(this@MainActivity, currFrom, currTo)
                        renderActiveTab()
                    }
                }
                if (idx > 0) boardList.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1)))
                boardList.addView(row)
            }
        }

        refreshOutputs(currAmountText)
        watch(amountField) {
            currAmountText = it
            syncAmtChips(it)
            refreshOutputs(it)
        }

        scroll.addView(col)
        return scroll
    }

    private fun currencyPickerButton(caption: String, code: String, onClick: () -> Unit): LinearLayout {
        val r = dp(this, 14)
        val ar = SahlUi.isArabic(this)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = SahlUi.ripple(SahlUi.shape(p.surfaceAlt, r, dp(this@MainActivity, 1), p.ring), p.gold, r)
            setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 8), dp(this@MainActivity, 10), dp(this@MainActivity, 8))
            addView(SahlUi.label(this@MainActivity, caption, p, 11f, color = p.muted))
            val row = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(SahlUi.label(this@MainActivity, code, p, 16f, bold = true), lp(0, WRAP_CONTENT, 1f))
                addView(SahlUi.icon(this@MainActivity, R.drawable.ic_expand_more, p.muted, 18))
            }
            addView(row, lp(top = dp(this@MainActivity, 2)))
            addView(SahlUi.label(this@MainActivity, CurrencyEngine.currencyName(code, ar), p, 11f, color = p.muted).apply {
                maxLines = 1
            })
            isClickable = true
            isFocusable = true
            setOnClickListener { haptic(this); onClick() }
        }
    }

    private fun openCurrencyPickerSheet(title: String, selectedCode: String, onPick: (String) -> Unit) {
        val ar = SahlUi.isArabic(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val searchField = SahlUi.textField(this, getString(R.string.currency_search_hint), p)
        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(SahlUi.icon(this@MainActivity, R.drawable.ic_search, p.muted, 20), lp(dp(this@MainActivity, 20), dp(this@MainActivity, 20), end = dp(this@MainActivity, 8)))
            addView(searchField, lp(0, WRAP_CONTENT, 1f))
        }
        col.addView(searchRow, lp(bottom = dp(this, 10)))

        val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(listContainer)
        lateinit var dialog: android.app.Dialog

        fun populate(query: String) {
            listContainer.removeAllViews()
            val codes = CurrencyEngine.filterCurrencies(currencySnapshot.rates.keys, query, ar)
            codes.forEach { code ->
                val name = CurrencyEngine.currencyName(code, ar)
                val labelText = if (name == code) code else "$code — $name"
                listContainer.addView(
                    SahlUi.sheetRow(this, p, labelText, 0, selected = code == selectedCode) {
                        dialog.dismiss()
                        onPick(code)
                    },
                )
            }
        }

        populate("")
        watch(searchField) { populate(it) }
        dialog = SahlUi.bottomSheet(this, "$title · ${getString(R.string.currency_search)}", col)
    }

    private fun refreshCurrencyRates(silent: Boolean) {
        if (currRefreshing) return
        currRefreshing = true
        if (activeTab == Tab.CURRENCY) renderActiveTab()

        netExecutor.execute {
            val result = runCatching { CurrencyEngine.fetchLatestJson() }
            mainHandler.post {
                currRefreshing = false
                if (isFinishing || isDestroyed) return@post
                result.onSuccess { json ->
                    val saved = CurrencyCacheStore.saveJson(this, json)
                    if (saved != null) {
                        currencySnapshot = saved
                        if (!silent) {
                            Toast.makeText(this, getString(R.string.currency_updated_fmt, getString(R.string.currency_just_now)), Toast.LENGTH_SHORT).show()
                        }
                    } else if (!silent) {
                        Toast.makeText(this, getString(R.string.currency_update_failed), Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    if (!silent) {
                        val msg = if (currencySnapshot.isLiveCache) R.string.currency_offline_kept else R.string.currency_update_failed
                        Toast.makeText(this, getString(msg), Toast.LENGTH_SHORT).show()
                    }
                }
                if (activeTab == Tab.CURRENCY) renderActiveTab()
            }
        }
    }

    private fun formatAge(cachedAtMs: Long): String {
        val diffMin = ((System.currentTimeMillis() - cachedAtMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1L -> getString(R.string.currency_just_now)
            diffMin < 60L -> getString(R.string.currency_mins_ago_fmt, NumeralFormatter.localizeDigits(diffMin.toString(), numeralStyle))
            else -> {
                val hrs = diffMin / 60L
                getString(R.string.currency_hours_ago_fmt, NumeralFormatter.localizeDigits(hrs.toString(), numeralStyle))
            }
        }
    }

    // ------------------------------------------------------------------ TAB 3: UNIT CONVERTER

    private fun buildConverterTab(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 8), dp(this@MainActivity, 14), dp(this@MainActivity, 20))
        }

        // Pinned favorite conversions
        val favorites = FavoriteConversionsStore.load(this)
        if (favorites.isNotEmpty()) {
            col.addView(SahlUi.label(this, getString(R.string.pinned_conversions), p, 12f, color = p.muted), lp(bottom = dp(this, 6)))
            val favScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val favRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val currentFromSym = convCategory.units[convFromIndex].symbol
            val currentToSym = convCategory.units[convToIndex].symbol
            favorites.forEachIndexed { i, fav ->
                val isCurrent = fav.categoryId == convCategory.id && fav.fromSymbol == currentFromSym && fav.toSymbol == currentToSym
                val chip = SahlUi.chip(this, fav.label(), p, selected = isCurrent) {
                    haptic(favRow)
                    val targetCat = UnitCategory.entries.firstOrNull { it.id == fav.categoryId } ?: return@chip
                    val fIdx = targetCat.units.indexOfFirst { it.symbol == fav.fromSymbol }.coerceAtLeast(0)
                    val tIdx = targetCat.units.indexOfFirst { it.symbol == fav.toSymbol }.coerceAtLeast(0)
                    convCategory = targetCat
                    convFromIndex = fIdx
                    convToIndex = tIdx
                    renderActiveTab()
                }.apply {
                    setOnLongClickListener {
                        FavoriteConversionsStore.toggle(this@MainActivity, fav)
                        Toast.makeText(this@MainActivity, getString(R.string.pinned_removed), Toast.LENGTH_SHORT).show()
                        renderActiveTab()
                        true
                    }
                }
                favRow.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (i > 0) dp(this, 7) else 0))
            }
            favScroll.addView(favRow)
            col.addView(favScroll, lp(bottom = dp(this, 10)))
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
        val currentFav = UnitFavorite(convCategory.id, fromUnit.symbol, toUnit.symbol)
        val isPinned = FavoriteConversionsStore.isPinned(this, currentFav)

        // Main conversion card
        val mainCard = SahlUi.card(this, p, 16)
        val cardTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(SahlUi.label(this@MainActivity, getString(R.string.convert_value), p, 12.5f, color = p.muted), lp(0, WRAP_CONTENT, 1f))
            addView(
                SahlUi.iconButton(
                    this@MainActivity,
                    if (isPinned) R.drawable.ic_star else R.drawable.ic_star_outline,
                    getString(R.string.pin_favorite),
                    p,
                    tint = if (isPinned) p.gold else p.muted,
                ) {
                    haptic(mainCard)
                    val nowPinned = FavoriteConversionsStore.toggle(this@MainActivity, currentFav)
                    Toast.makeText(
                        this@MainActivity,
                        getString(if (nowPinned) R.string.pinned_saved else R.string.pinned_removed),
                        Toast.LENGTH_SHORT,
                    ).show()
                    renderActiveTab()
                }.apply { layoutParams = LinearLayout.LayoutParams(dp(this@MainActivity, 36), dp(this@MainActivity, 36)) },
            )
        }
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

        val resultValueView = resultValueText(28f, p.accent)
        val resultRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(resultValueView, lp(0, WRAP_CONTENT, 1f))
            addView(
                SahlUi.iconButton(this@MainActivity, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                    haptic(mainCard)
                    val text = resultValueView.text?.toString().orEmpty()
                    if (text.isNotEmpty() && text != "—") copyText(text)
                },
            )
        }

        mainCard.addView(cardTopRow)
        mainCard.addView(inputField, lp(top = dp(this, 4)))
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
                    addView(SahlUi.label(this@MainActivity, unit.symbol, p, 14f, bold = unit.symbol == toUnit.symbol, color = if (unit.symbol == toUnit.symbol) p.accent else p.muted), lp(dp(this@MainActivity, 72), WRAP_CONTENT))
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
        watch(inputField) {
            convInputText = it
            refreshOutputs(it)
        }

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
            UnitCategory.FLOW_RATE -> R.string.cat_flow_rate
            UnitCategory.POWER -> R.string.cat_power
            UnitCategory.ENERGY -> R.string.cat_energy
        },
    )

    // ------------------------------------------------------------------ TAB 4: SMART TOOLS

    private fun buildToolsTab(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 8), dp(this@MainActivity, 14), dp(this@MainActivity, 20))
        }

        // Category filter chips
        val filterScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val filterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val filters = listOf(
            ToolsFilter.ALL to R.string.tools_all,
            ToolsFilter.DATE to R.string.tools_date,
            ToolsFilter.TIP to R.string.tools_tip,
            ToolsFilter.LOAN to R.string.tools_loan,
            ToolsFilter.PERCENT to R.string.tools_percent,
        )
        filters.forEachIndexed { idx, (f, labelRes) ->
            filterRow.addView(
                SahlUi.chip(this, getString(labelRes), p, selected = toolsFilter == f) {
                    haptic(filterRow)
                    toolsFilter = f
                    renderActiveTab()
                },
                lp(WRAP_CONTENT, WRAP_CONTENT, start = if (idx > 0) dp(this, 8) else 0),
            )
        }
        filterScroll.addView(filterRow)
        col.addView(filterScroll, lp(bottom = dp(this, 12)))

        var added = 0
        fun addCard(view: View) {
            col.addView(view, lp(top = if (added > 0) dp(this, 12) else 0))
            added++
        }

        if (toolsFilter == ToolsFilter.ALL || toolsFilter == ToolsFilter.DATE) addCard(buildDateDurationCard())
        if (toolsFilter == ToolsFilter.ALL || toolsFilter == ToolsFilter.TIP) addCard(buildBillSplitCard())
        if (toolsFilter == ToolsFilter.ALL || toolsFilter == ToolsFilter.LOAN) addCard(buildLoanCard())
        if (toolsFilter == ToolsFilter.ALL || toolsFilter == ToolsFilter.PERCENT) {
            addCard(buildPercentOfCard())
            addCard(buildPercentChangeCard())
            addCard(buildDiscountVatCard())
        }

        scroll.addView(col)
        return scroll
    }

    private fun buildDateDurationCard(): View {
        val card = SahlUi.card(this, p, 16)
        card.addView(SahlUi.label(this, getString(R.string.date_calc_title), p, 15.5f, bold = true))

        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(
                SahlUi.chip(this@MainActivity, getString(R.string.date_mode_between), p, selected = !dateModeAdd) {
                    dateModeAdd = false; renderActiveTab()
                },
            )
            addView(
                SahlUi.chip(this@MainActivity, getString(R.string.date_mode_add), p, selected = dateModeAdd) {
                    dateModeAdd = true; renderActiveTab()
                },
                lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@MainActivity, 8)),
            )
        }
        card.addView(modeRow, lp(top = dp(this, 10)))

        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        fun formatDateDisplay(d: LocalDate): String = NumeralFormatter.localizeDigits(d.format(fmt), numeralStyle)

        if (!dateModeAdd) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(
                    datePickerButton(getString(R.string.date_start), formatDateDisplay(dateStart)) {
                        openDateSheet(getString(R.string.date_start), dateStart) { d -> dateStart = d; renderActiveTab() }
                    },
                    lp(0, WRAP_CONTENT, 1f),
                )
                addView(
                    datePickerButton(getString(R.string.date_end), formatDateDisplay(dateEnd)) {
                        openDateSheet(getString(R.string.date_end), dateEnd) { d -> dateEnd = d; renderActiveTab() }
                    },
                    lp(0, WRAP_CONTENT, 1f, start = dp(this@MainActivity, 10)),
                )
            }
            card.addView(row, lp(top = dp(this, 12)))

            val res = EverydayTools.durationBetween(dateStart, dateEnd)
            val daysOut = resultValueText(26f, if (res.isNegative) p.red else p.accent)
            val sign = if (res.isNegative) "−" else ""
            daysOut.text = getString(R.string.date_total_days_fmt, sign + NumeralFormatter.localizeDigits(res.totalDays.toString(), numeralStyle))
            card.addView(resultRowWithCopy(getString(R.string.pct_result), daysOut), lp(top = dp(this, 12)))

            val weeksText = getString(
                R.string.date_weeks_fmt,
                NumeralFormatter.localizeDigits(res.weeks.toString(), numeralStyle),
                NumeralFormatter.localizeDigits(res.remainingDaysAfterWeeks.toString(), numeralStyle),
            )
            val ymdText = getString(
                R.string.date_ymd_fmt,
                NumeralFormatter.localizeDigits(res.years.toString(), numeralStyle),
                NumeralFormatter.localizeDigits(res.months.toString(), numeralStyle),
                NumeralFormatter.localizeDigits(res.days.toString(), numeralStyle),
            )
            val pills = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(SahlUi.chip(this@MainActivity, weeksText, p, selected = false) {})
                addView(SahlUi.chip(this@MainActivity, ymdText, p, selected = false) {}, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@MainActivity, 8)))
            }
            card.addView(pills, lp(top = dp(this, 6)))
        } else {
            card.addView(
                datePickerButton(getString(R.string.date_base), formatDateDisplay(dateBase)) {
                    openDateSheet(getString(R.string.date_base), dateBase) { d -> dateBase = d; renderActiveTab() }
                },
                lp(top = dp(this, 12)),
            )
            val offsetField = SahlUi.numberField(this, getString(R.string.date_days_offset), p).apply {
                setText(dateOffsetText)
            }
            card.addView(labeledInput(getString(R.string.date_days_offset), offsetField), lp(top = dp(this, 10)))

            val quickOffsets = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            listOf("-30", "+7", "+30", "+90").forEachIndexed { i, off ->
                quickOffsets.addView(
                    SahlUi.chip(this@MainActivity, NumeralFormatter.localizeDigits(off, numeralStyle), p, selected = false) {
                        haptic(quickOffsets)
                        val clean = off.removePrefix("+")
                        dateOffsetText = clean
                        offsetField.setText(clean)
                    },
                    lp(WRAP_CONTENT, WRAP_CONTENT, start = if (i > 0) dp(this@MainActivity, 6) else 0),
                )
            }
            card.addView(quickOffsets, lp(top = dp(this, 8)))

            val outView = resultValueText(26f, p.accent)
            card.addView(resultRowWithCopy(getString(R.string.date_result_date), outView), lp(top = dp(this, 12)))

            fun updateOffset() {
                val n = parseDecimal(dateOffsetText)?.toLong()
                outView.text = if (n != null) formatDateDisplay(EverydayTools.addDays(dateBase, n)) else "—"
            }
            updateOffset()
            watch(offsetField) { dateOffsetText = it; updateOffset() }
        }
        return card
    }

    private fun datePickerButton(caption: String, dateText: String, onClick: () -> Unit): LinearLayout {
        val r = dp(this, 14)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = SahlUi.ripple(SahlUi.shape(p.surfaceAlt, r, dp(this@MainActivity, 1), p.ring), p.gold, r)
            setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 8), dp(this@MainActivity, 10), dp(this@MainActivity, 8))
            addView(SahlUi.label(this@MainActivity, caption, p, 11f, color = p.muted))
            val row = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(SahlUi.label(this@MainActivity, dateText, p, 14.5f, bold = true).apply {
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    textDirection = View.TEXT_DIRECTION_LTR
                }, lp(0, WRAP_CONTENT, 1f))
                addView(SahlUi.icon(this@MainActivity, R.drawable.ic_calendar, p.accent, 18))
            }
            addView(row, lp(top = dp(this@MainActivity, 3)))
            isClickable = true
            isFocusable = true
            setOnClickListener { haptic(this); onClick() }
        }
    }

    private fun openDateSheet(title: String, initial: LocalDate, onPick: (LocalDate) -> Unit) {
        val picker = DatePicker(this).apply {
            init(initial.year, initial.monthValue - 1, initial.dayOfMonth, null)
        }
        SahlUi.bottomSheet(
            this,
            title,
            picker,
            actions = listOf(
                SahlUi.Action(getString(R.string.cancel)),
                SahlUi.Action(getString(R.string.ok), primary = true) {
                    onPick(LocalDate.of(picker.year, picker.month + 1, picker.dayOfMonth))
                },
            ),
        )
    }

    private fun buildBillSplitCard(): View {
        val card = SahlUi.card(this, p, 16)
        card.addView(SahlUi.label(this, getString(R.string.bill_title), p, 15.5f, bold = true))

        val totalField = SahlUi.numberField(this, getString(R.string.bill_total), p).apply { setText(billTotalText) }
        val tipField = SahlUi.numberField(this, getString(R.string.bill_tip_pct), p).apply { setText(billTipPctText) }
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(labeledInput(getString(R.string.bill_total), totalField), lp(0, WRAP_CONTENT, 1.3f))
            addView(labeledInput(getString(R.string.bill_tip_pct), tipField), lp(0, WRAP_CONTENT, 0.9f, start = dp(this@MainActivity, 10)))
        }
        card.addView(row1, lp(top = dp(this, 10)))

        val tipValues = listOf("0", "5", "10", "15", "20")
        val tipChipViews = mutableListOf<TextView>()
        val tipChips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun syncTipChips(current: String) {
            val clean = NumeralFormatter.toAsciiDigits(current).trim()
            tipValues.forEachIndexed { i, v -> updateChipStyle(tipChipViews[i], clean == v) }
        }
        tipValues.forEachIndexed { idx, pct ->
            val chip = SahlUi.chip(this, NumeralFormatter.localizeDigits("$pct%", numeralStyle), p, selected = billTipPctText == pct) {
                haptic(tipChips)
                billTipPctText = pct
                tipField.setText(pct)
                syncTipChips(pct)
            }
            tipChipViews.add(chip)
            tipChips.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (idx > 0) dp(this, 6) else 0))
        }
        card.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(tipChips) }, lp(top = dp(this, 8)))

        val peopleCountLabel = SahlUi.label(this, NumeralFormatter.localizeDigits(billPeople.toString(), numeralStyle), p, 16f, bold = true).apply {
            gravity = Gravity.CENTER
            minWidth = dp(this@MainActivity, 36)
        }
        val peopleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(SahlUi.label(this@MainActivity, getString(R.string.bill_people), p, 13.5f, color = p.muted), lp(0, WRAP_CONTENT, 1f))
            addView(SahlUi.chip(this@MainActivity, "−", p, selected = false) {
                if (billPeople > 1) {
                    haptic(this@apply)
                    billPeople--
                    peopleCountLabel.text = NumeralFormatter.localizeDigits(billPeople.toString(), numeralStyle)
                }
            })
            addView(peopleCountLabel, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@MainActivity, 8), end = dp(this@MainActivity, 8)))
            addView(SahlUi.chip(this@MainActivity, "+", p, selected = false) {
                haptic(this@apply)
                billPeople++
                peopleCountLabel.text = NumeralFormatter.localizeDigits(billPeople.toString(), numeralStyle)
            })
        }
        card.addView(peopleRow, lp(top = dp(this, 10)))

        val tipOut = resultValueText(14f, p.muted)
        val tipPersonOut = resultValueText(14f, p.muted)
        val totalOut = resultValueText(14.5f, p.ink)
        val perPersonOut = resultValueText(26f, p.accent)

        card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
        card.addView(summaryLine(getString(R.string.bill_tip_amount), tipOut))
        card.addView(summaryLine(getString(R.string.bill_tip_per_person), tipPersonOut), lp(top = dp(this, 4)))
        card.addView(summaryLine(getString(R.string.bill_grand_total), totalOut), lp(top = dp(this, 4)))
        card.addView(resultRowWithCopy(getString(R.string.bill_per_person), perPersonOut), lp(top = dp(this, 10)))

        fun update() {
            val bill = parseDecimal(billTotalText)
            val tip = parseDecimal(billTipPctText) ?: BigDecimal.ZERO
            if (bill == null) {
                tipOut.text = "—"; tipPersonOut.text = "—"; totalOut.text = "—"; perPersonOut.text = "—"
                return
            }
            val r = EverydayTools.calculateBillSplit(bill, tip, billPeople)
            tipOut.text = NumeralFormatter.formatMoney(r.tipAmount, numeralStyle)
            tipPersonOut.text = NumeralFormatter.formatMoney(r.tipPerPerson, numeralStyle)
            totalOut.text = NumeralFormatter.formatMoney(r.totalWithTip, numeralStyle)
            perPersonOut.text = NumeralFormatter.formatMoney(r.perPerson, numeralStyle)
        }
        update()
        watch(totalField) { billTotalText = it; update() }
        watch(tipField) { billTipPctText = it; syncTipChips(it); update() }
        peopleRow.getChildAt(1).setOnClickListener {
            if (billPeople > 1) {
                haptic(it)
                billPeople--
                peopleCountLabel.text = NumeralFormatter.localizeDigits(billPeople.toString(), numeralStyle)
                update()
            }
        }
        peopleRow.getChildAt(3).setOnClickListener {
            haptic(it)
            billPeople++
            peopleCountLabel.text = NumeralFormatter.localizeDigits(billPeople.toString(), numeralStyle)
            update()
        }
        return card
    }

    private fun buildLoanCard(): View {
        val card = SahlUi.card(this, p, 16)
        card.addView(SahlUi.label(this, getString(R.string.loan_title), p, 15.5f, bold = true))

        val principalField = SahlUi.numberField(this, getString(R.string.loan_principal), p).apply { setText(loanPrincipalText) }
        val rateField = SahlUi.numberField(this, getString(R.string.loan_rate), p).apply { setText(loanRateText) }
        val monthsField = SahlUi.numberField(this, getString(R.string.loan_months), p).apply { setText(loanMonthsText) }

        card.addView(labeledInput(getString(R.string.loan_principal), principalField), lp(top = dp(this, 10)))
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(labeledInput(getString(R.string.loan_rate), rateField), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput(getString(R.string.loan_months), monthsField), lp(0, WRAP_CONTENT, 1f, start = dp(this@MainActivity, 10)))
        }
        card.addView(row2, lp(top = dp(this, 10)))

        val monthValues = listOf("12", "24", "36", "48", "60")
        val monthChipViews = mutableListOf<TextView>()
        val monthChips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun syncMonthChips(current: String) {
            val clean = NumeralFormatter.toAsciiDigits(current).trim()
            monthValues.forEachIndexed { i, m -> updateChipStyle(monthChipViews[i], clean == m) }
        }
        monthValues.forEachIndexed { idx, m ->
            val chip = SahlUi.chip(this, NumeralFormatter.localizeDigits(m, numeralStyle), p, selected = loanMonthsText == m) {
                haptic(monthChips)
                loanMonthsText = m
                monthsField.setText(m)
                syncMonthChips(m)
            }
            monthChipViews.add(chip)
            monthChips.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (idx > 0) dp(this, 6) else 0))
        }
        card.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(monthChips) }, lp(top = dp(this, 8)))

        val monthlyOut = resultValueText(26f, p.accent)
        val interestOut = resultValueText(14.5f, p.gold)
        val totalOut = resultValueText(14.5f, p.ink)

        // Visual Principal vs Interest bar (Emerald vs Gold) + compact percentage legend
        val principalBar = View(this).apply { background = SahlUi.shape(p.accent, dp(this@MainActivity, 4)) }
        val interestBar = View(this).apply { background = SahlUi.shape(p.gold, dp(this@MainActivity, 4)) }
        val splitBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            addView(principalBar, LinearLayout.LayoutParams(0, dp(this@MainActivity, 8), 0.8f))
            addView(interestBar, LinearLayout.LayoutParams(0, dp(this@MainActivity, 8), 0.2f).apply { marginStart = dp(this@MainActivity, 2) })
        }
        val principalPctLabel = SahlUi.label(this, "", p, 11.5f, color = p.accent)
        val interestPctLabel = SahlUi.label(this, "", p, 11.5f, color = p.gold)
        val legendRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(View(this@MainActivity).apply { background = SahlUi.oval(p.accent) }, lp(dp(this@MainActivity, 7), dp(this@MainActivity, 7), end = dp(this@MainActivity, 5)))
            addView(principalPctLabel, lp(0, WRAP_CONTENT, 1f))
            addView(View(this@MainActivity).apply { background = SahlUi.oval(p.gold) }, lp(dp(this@MainActivity, 7), dp(this@MainActivity, 7), end = dp(this@MainActivity, 5)))
            addView(interestPctLabel)
        }

        card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
        card.addView(resultRowWithCopy(getString(R.string.loan_monthly), monthlyOut))
        card.addView(splitBar, lp(top = dp(this, 10), bottom = dp(this, 6)))
        card.addView(legendRow, lp(bottom = dp(this, 8)))
        card.addView(summaryLine(getString(R.string.loan_total_interest), interestOut))
        card.addView(summaryLine(getString(R.string.loan_total_payment), totalOut), lp(top = dp(this, 4)))

        fun update() {
            val principal = parseDecimal(loanPrincipalText)
            val rate = parseDecimal(loanRateText) ?: BigDecimal.ZERO
            val months = parseDecimal(loanMonthsText)?.toInt() ?: 0
            if (principal == null || months <= 0) {
                monthlyOut.text = "—"; interestOut.text = "—"; totalOut.text = "—"
                principalPctLabel.text = ""; interestPctLabel.text = ""
                return
            }
            val r = EverydayTools.calculateLoan(principal, rate, months)
            monthlyOut.text = NumeralFormatter.formatMoney(r.monthlyPayment, numeralStyle)
            interestOut.text = NumeralFormatter.formatMoney(r.totalInterest, numeralStyle)
            totalOut.text = NumeralFormatter.formatMoney(r.totalPayment, numeralStyle)
            val intW = r.interestShare.coerceIn(0f, 1f)
            val intPct = kotlin.math.round(intW * 100f).toInt()
            val priPct = (100 - intPct).coerceAtLeast(0)
            principalPctLabel.text = "${getString(R.string.loan_principal_label)} ${NumeralFormatter.localizeDigits("$priPct%", numeralStyle)}"
            interestPctLabel.text = "${getString(R.string.loan_total_interest)} ${NumeralFormatter.localizeDigits("$intPct%", numeralStyle)}"
            (principalBar.layoutParams as LinearLayout.LayoutParams).weight = (1f - intW).coerceAtLeast(0.01f)
            (interestBar.layoutParams as LinearLayout.LayoutParams).weight = intW.coerceAtLeast(0.01f)
            interestBar.visibility = if (intW <= 0.001f) View.GONE else View.VISIBLE
            splitBar.requestLayout()
        }
        update()
        watch(principalField) { loanPrincipalText = it; update() }
        watch(rateField) { loanRateText = it; update() }
        watch(monthsField) { loanMonthsText = it; syncMonthChips(it); update() }
        return card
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

    private fun watch(field: EditText, onChange: (String) -> Unit) {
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
