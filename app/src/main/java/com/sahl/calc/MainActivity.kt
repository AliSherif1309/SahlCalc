package com.sahl.calc

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.sahl.calc.SahlUi.dp
import com.sahl.calc.SahlUi.lp
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * SahlCalc v0.3.0: modularized pure-platform Arabic/English Emerald & Gold flagship calculator.
 * Hosts shared state, lifecycle, cross-tab send helpers, navigation shell, and shared UI utilities.
 * Tab views live in CalculatorTab.kt, CurrencyTab.kt, ConverterTab.kt, ToolsTab.kt, and Sheets.kt.
 */
class MainActivity : Activity() {

    internal enum class Tab { CALC, CURRENCY, CONVERT, TOOLS }
    internal enum class ToolsFilter { ALL, ZAKAT, LOAN, DATE, TIP, PERCENT, BMI, PROG, EQ }

    internal lateinit var p: SahlUi.Palette
    internal var numeralStyle = NumeralStyle.WESTERN
    internal var angleUnit = AngleUnit.DEG
    internal var sciOpen = false
    internal var sciSecond = false
    internal var haptics = true
    internal var activeTab = Tab.CALC
    internal var toolsFilter = ToolsFilter.ALL

    // Calculator state
    internal var expression = ""
    internal var justEvaluated = false
    internal var lastAnswer: BigDecimal? = null
    internal val undoStack = ArrayDeque<String>()
    internal lateinit var memory: CalculatorMemory
    internal var exprEdit: EditText? = null
    internal var previewView: TextView? = null
    internal var fractionChip: TextView? = null
    internal var miniTapeView: LinearLayout? = null
    internal var sciContainer: LinearLayout? = null
    internal var sciToggleChip: TextView? = null
    internal var sciSecondChip: TextView? = null
    internal var sciRowsContainer: LinearLayout? = null
    internal var angleChip: TextView? = null
    internal var memBadgeChip: TextView? = null
    internal var memRecallKey: TextView? = null
    internal var undoBtn: ImageView? = null
    internal var displayCardView: LinearLayout? = null
    internal var basicKeyRows: List<LinearLayout> = emptyList()

    // Currency state
    internal var currencySnapshot = CurrencyEngine.resolveSnapshot(null, 0L)
    internal var currFrom = "USD"
    internal var currTo = "EGP"
    internal var currAmountText = "100"
    internal var currRefreshing = false
    internal var currAutoRefreshAttempted = false
    internal val mainHandler = Handler(Looper.getMainLooper())
    internal val netExecutor = Executors.newSingleThreadExecutor()

    // Converter state
    internal var convCategory = UnitCategory.LENGTH
    internal var convFromIndex = 2 // m
    internal var convToIndex = 3   // km
    internal var convInputText = "1"
    internal var convSearchQuery = ""

    // Everyday tools state
    internal var dateModeAdd = false
    internal var dateStart: LocalDate = LocalDate.now()
    internal var dateEnd: LocalDate = LocalDate.now().plusDays(30)
    internal var dateBase: LocalDate = LocalDate.now()
    internal var dateOffsetText = "30"
    internal var dateWeekendFriSat = true

    internal var billTotalText = "200"
    internal var billTaxPctText = "0"
    internal var billTipPctText = "15"
    internal var billPeople = 2
    internal var billRoundUp = false

    internal var loanPrincipalText = "50000"
    internal var loanDownPaymentText = "0"
    internal var loanRateText = "8.5"
    internal var loanMonthsText = "36"
    internal var loanFlatMode = false

    // Percentage & VAT state
    internal var pctOfPercent = "15"
    internal var pctOfBase = "200"
    internal var chgFrom = "100"
    internal var chgTo = "125"
    internal var discPrice = "250"
    internal var discPct = "20"
    internal var vatPct = "15"
    internal var vatReverseMode = false

    // Zakat state
    internal var zakatNisabGold = true
    internal var zakatCash = "10000"
    internal var zakatGoldGrams = "0"
    internal var zakatGoldKarat = GoldKarat.K21
    internal var zakatGoldPrice24k = "85"
    internal var zakatSilverPrice = "1"
    internal var zakatInvestments = "0"
    internal var zakatDebts = "0"

    // BMI state
    internal var bmiMetric = true
    internal var bmiWeightText = "72"
    internal var bmiHeightCmText = "175"
    internal var bmiHeightFtText = "5"
    internal var bmiHeightInText = "9"
    internal var bmiAgeText = "30"
    internal var bmiMale = true

    // Programmer state
    internal var progInputRadix = Radix.DEC
    internal var progInputText = "255"
    internal var progOperandBText = "15"
    internal var progSelectedOp = BitwiseOp.AND

    // Equation solver state
    internal var eqLinearMode = false
    internal var eqA = "1"
    internal var eqB = "-3"
    internal var eqC = "2"
    internal var eqA1 = "2"
    internal var eqB1 = "1"
    internal var eqC1 = "5"
    internal var eqA2 = "1"
    internal var eqB2 = "-1"
    internal var eqC2 = "1"

    internal lateinit var contentFrame: FrameLayout
    internal lateinit var tabBar: LinearLayout

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(SahlUi.localize(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        memory = MemoryStore.load(this)
        currencySnapshot = CurrencyCacheStore.load(this)
        currFrom = CurrencyCacheStore.fromCode(this)
        currTo = CurrencyCacheStore.toCode(this)

        savedInstanceState?.let { s ->
            expression = s.getString("expr", "")
            justEvaluated = s.getBoolean("just_eval", false)
            sciSecond = s.getBoolean("sci_second", false)
            s.getString("last_ans")?.let { a -> runCatching { lastAnswer = BigDecimal(a) } }
            activeTab = Tab.entries.getOrElse(s.getInt("tab", 0)) { Tab.CALC }
            toolsFilter = ToolsFilter.entries.getOrElse(s.getInt("tools_filter", 0)) { ToolsFilter.ALL }
            convCategory = UnitCategory.entries.getOrElse(s.getInt("conv_cat", 0)) { UnitCategory.LENGTH }
            convFromIndex = s.getInt("conv_from", 0).coerceIn(0, convCategory.units.lastIndex)
            convToIndex = s.getInt("conv_to", 1).coerceIn(0, convCategory.units.lastIndex)
            convInputText = s.getString("conv_val", "1")
            convSearchQuery = s.getString("conv_search", "")
            currAmountText = s.getString("curr_amt", "100")

            dateModeAdd = s.getBoolean("date_mode_add", false)
            dateOffsetText = s.getString("date_offset", "30")
            dateWeekendFriSat = s.getBoolean("date_weekend_fri_sat", true)
            s.getString("date_start")?.let { d -> runCatching { dateStart = LocalDate.parse(d) } }
            s.getString("date_end")?.let { d -> runCatching { dateEnd = LocalDate.parse(d) } }
            s.getString("date_base")?.let { d -> runCatching { dateBase = LocalDate.parse(d) } }

            billTotalText = s.getString("bill_total", "200")
            billTaxPctText = s.getString("bill_tax", "0")
            billTipPctText = s.getString("bill_tip", "15")
            billPeople = s.getInt("bill_people", 2).coerceAtLeast(1)
            billRoundUp = s.getBoolean("bill_round_up", false)

            loanPrincipalText = s.getString("loan_p", "50000")
            loanDownPaymentText = s.getString("loan_down", "0")
            loanRateText = s.getString("loan_r", "8.5")
            loanMonthsText = s.getString("loan_m", "36")
            loanFlatMode = s.getBoolean("loan_flat", false)

            discPrice = s.getString("disc_price", "250")
            discPct = s.getString("disc_pct", "20")
            vatPct = s.getString("vat_pct", "15")
            vatReverseMode = s.getBoolean("vat_reverse", false)

            zakatNisabGold = s.getBoolean("zakat_nisab_gold", true)
            zakatCash = s.getString("zakat_cash", "10000")
            zakatGoldGrams = s.getString("zakat_gold_g", "0")
            zakatGoldKarat = GoldKarat.entries.getOrElse(s.getInt("zakat_karat", GoldKarat.K21.ordinal)) { GoldKarat.K21 }
            zakatGoldPrice24k = s.getString("zakat_gold_price", "85")
            zakatSilverPrice = s.getString("zakat_silver_price", "1")
            zakatInvestments = s.getString("zakat_inv", "0")
            zakatDebts = s.getString("zakat_debts", "0")

            bmiMetric = s.getBoolean("bmi_metric", true)
            bmiWeightText = s.getString("bmi_w", "72")
            bmiHeightCmText = s.getString("bmi_h_cm", "175")
            bmiHeightFtText = s.getString("bmi_h_ft", "5")
            bmiHeightInText = s.getString("bmi_h_in", "9")
            bmiAgeText = s.getString("bmi_age", "30")
            bmiMale = s.getBoolean("bmi_male", true)

            progInputRadix = Radix.entries.getOrElse(s.getInt("prog_radix", 0)) { Radix.DEC }
            progInputText = s.getString("prog_in", "255")
            progOperandBText = s.getString("prog_b", "15")
            progSelectedOp = BitwiseOp.entries.getOrElse(s.getInt("prog_op", 0)) { BitwiseOp.AND }

            eqLinearMode = s.getBoolean("eq_linear", false)
            eqA = s.getString("eq_a", "1")
            eqB = s.getString("eq_b", "-3")
            eqC = s.getString("eq_c", "2")
            eqA1 = s.getString("eq_a1", "2")
            eqB1 = s.getString("eq_b1", "1")
            eqC1 = s.getString("eq_c1", "5")
            eqA2 = s.getString("eq_a2", "1")
            eqB2 = s.getString("eq_b2", "-1")
            eqC2 = s.getString("eq_c2", "1")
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
        outState.putBoolean("sci_second", sciSecond)
        lastAnswer?.let { outState.putString("last_ans", it.toPlainString()) }
        outState.putInt("tab", activeTab.ordinal)
        outState.putInt("tools_filter", toolsFilter.ordinal)
        outState.putInt("conv_cat", convCategory.ordinal)
        outState.putInt("conv_from", convFromIndex)
        outState.putInt("conv_to", convToIndex)
        outState.putString("conv_val", convInputText)
        outState.putString("conv_search", convSearchQuery)
        outState.putString("curr_amt", currAmountText)

        outState.putBoolean("date_mode_add", dateModeAdd)
        outState.putString("date_offset", dateOffsetText)
        outState.putBoolean("date_weekend_fri_sat", dateWeekendFriSat)
        outState.putString("date_start", dateStart.toString())
        outState.putString("date_end", dateEnd.toString())
        outState.putString("date_base", dateBase.toString())

        outState.putString("bill_total", billTotalText)
        outState.putString("bill_tax", billTaxPctText)
        outState.putString("bill_tip", billTipPctText)
        outState.putInt("bill_people", billPeople)
        outState.putBoolean("bill_round_up", billRoundUp)

        outState.putString("loan_p", loanPrincipalText)
        outState.putString("loan_down", loanDownPaymentText)
        outState.putString("loan_r", loanRateText)
        outState.putString("loan_m", loanMonthsText)
        outState.putBoolean("loan_flat", loanFlatMode)

        outState.putString("disc_price", discPrice)
        outState.putString("disc_pct", discPct)
        outState.putString("vat_pct", vatPct)
        outState.putBoolean("vat_reverse", vatReverseMode)

        outState.putBoolean("zakat_nisab_gold", zakatNisabGold)
        outState.putString("zakat_cash", zakatCash)
        outState.putString("zakat_gold_g", zakatGoldGrams)
        outState.putInt("zakat_karat", zakatGoldKarat.ordinal)
        outState.putString("zakat_gold_price", zakatGoldPrice24k)
        outState.putString("zakat_silver_price", zakatSilverPrice)
        outState.putString("zakat_inv", zakatInvestments)
        outState.putString("zakat_debts", zakatDebts)

        outState.putBoolean("bmi_metric", bmiMetric)
        outState.putString("bmi_w", bmiWeightText)
        outState.putString("bmi_h_cm", bmiHeightCmText)
        outState.putString("bmi_h_ft", bmiHeightFtText)
        outState.putString("bmi_h_in", bmiHeightInText)
        outState.putString("bmi_age", bmiAgeText)
        outState.putBoolean("bmi_male", bmiMale)

        outState.putInt("prog_radix", progInputRadix.ordinal)
        outState.putString("prog_in", progInputText)
        outState.putString("prog_b", progOperandBText)
        outState.putInt("prog_op", progSelectedOp.ordinal)

        outState.putBoolean("eq_linear", eqLinearMode)
        outState.putString("eq_a", eqA)
        outState.putString("eq_b", eqB)
        outState.putString("eq_c", eqC)
        outState.putString("eq_a1", eqA1)
        outState.putString("eq_b1", eqB1)
        outState.putString("eq_c1", eqC1)
        outState.putString("eq_a2", eqA2)
        outState.putString("eq_b2", eqB2)
        outState.putString("eq_c2", eqC2)
    }

    // ------------------------------------------------------------------ CROSS-TAB SEND HELPERS

    internal fun sendToCurrency(valueStr: String) {
        currAmountText = valueStr
        activeTab = Tab.CURRENCY
        renderTabBar()
        renderActiveTab()
    }

    internal fun sendToConverter(valueStr: String) {
        convInputText = valueStr
        activeTab = Tab.CONVERT
        renderTabBar()
        renderActiveTab()
    }

    internal fun sendToDiscount(valueStr: String) {
        discPrice = valueStr
        toolsFilter = ToolsFilter.PERCENT
        activeTab = Tab.TOOLS
        renderTabBar()
        renderActiveTab()
    }

    internal fun sendToLoan(valueStr: String) {
        loanPrincipalText = valueStr
        toolsFilter = ToolsFilter.LOAN
        activeTab = Tab.TOOLS
        renderTabBar()
        renderActiveTab()
    }

    // ------------------------------------------------------------------ SHELL

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            layoutDirection = if (SahlUi.isArabic(this@MainActivity)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        SahlUi.applyInsets(root)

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

        contentFrame = FrameLayout(this)
        root.addView(contentFrame, lp(MATCH_PARENT, 0, 1f))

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

    internal fun renderTabBar() {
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

    internal fun renderActiveTab() {
        contentFrame.removeAllViews()
        val view = when (activeTab) {
            Tab.CALC -> buildCalculatorTab()
            Tab.CURRENCY -> buildCurrencyTab()
            Tab.CONVERT -> buildConverterTab()
            Tab.TOOLS -> buildToolsTab()
        }
        contentFrame.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    // ------------------------------------------------------------------ SHARED HELPERS

    internal fun updateChipStyle(chip: TextView, selected: Boolean) {
        val r = dp(this, 16)
        chip.setTextColor(if (selected) p.accent else p.muted)
        chip.setTypeface(chip.typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
        chip.background = SahlUi.ripple(
            SahlUi.shape(if (selected) p.accentSoft else Color.TRANSPARENT, r, dp(this, 1), if (selected) p.accent else p.ring),
            p.gold,
            r,
        )
    }

    internal fun labeledInput(label: String, field: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(SahlUi.label(this@MainActivity, label, p, 12f, color = p.muted))
        addView(field, lp(top = dp(this@MainActivity, 4)))
    }

    internal fun resultValueText(sizeSp: Float, color: Int) = TextView(this).apply {
        textSize = sizeSp
        setTextColor(color)
        setTypeface(typeface, Typeface.BOLD)
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        textDirection = View.TEXT_DIRECTION_LTR
    }

    internal fun summaryLine(label: String, valueView: TextView) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(SahlUi.label(this@MainActivity, label, p, 13.5f, color = p.muted), lp(0, WRAP_CONTENT, 1f))
        addView(valueView)
    }

    internal fun resultRowWithCopy(label: String, valueView: TextView) = LinearLayout(this).apply {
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

    internal fun watch(field: EditText, onChange: (String) -> Unit) {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { onChange(s?.toString().orEmpty()) }
        })
    }

    internal fun parseDecimal(raw: String): BigDecimal? {
        val clean = NumeralFormatter.toAsciiDigits(raw).replace(",", "").trim()
        if (clean.isEmpty() || clean == "-" || clean == ".") return null
        return runCatching { BigDecimal(clean) }.getOrNull()
    }

    internal fun parseExprOrDecimal(raw: String): BigDecimal? =
        ExpressionEvaluator.evaluateOrDecimal(raw, angleUnit)

    internal fun hasMathOperator(raw: String): Boolean {
        val cleaned = NumeralFormatter.toAsciiDigits(raw).trim()
        if (cleaned.length <= 1) return false
        val withoutLeadingSign = if (cleaned.startsWith("-") || cleaned.startsWith("+") || cleaned.startsWith("−")) {
            cleaned.substring(1)
        } else {
            cleaned
        }
        return withoutLeadingSign.any { it in charArrayOf('+', '-', '−', '*', '×', '/', '÷', '^', '(', ')') }
    }

    internal fun copyText(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
        Toast.makeText(this, getString(R.string.copied), Toast.LENGTH_SHORT).show()
    }

    internal fun haptic(view: View) {
        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
}
