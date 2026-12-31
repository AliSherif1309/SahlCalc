package com.sahl.calc

import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.DatePicker
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.sahl.calc.SahlUi.dp
import com.sahl.calc.SahlUi.lp
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun MainActivity.buildToolsTab(): View {
    val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(this@buildToolsTab, 14), dp(this@buildToolsTab, 8), dp(this@buildToolsTab, 14), dp(this@buildToolsTab, 20))
    }

    val filterScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
    val filterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    val filters = listOf(
        MainActivity.ToolsFilter.ALL to R.string.tools_all,
        MainActivity.ToolsFilter.ZAKAT to R.string.tools_zakat,
        MainActivity.ToolsFilter.LOAN to R.string.tools_loan,
        MainActivity.ToolsFilter.DATE to R.string.tools_date,
        MainActivity.ToolsFilter.TIP to R.string.tools_tip,
        MainActivity.ToolsFilter.PERCENT to R.string.tools_percent,
        MainActivity.ToolsFilter.BMI to R.string.tools_bmi,
        MainActivity.ToolsFilter.PROG to R.string.tools_prog,
        MainActivity.ToolsFilter.EQ to R.string.tools_eq,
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

    if (toolsFilter == MainActivity.ToolsFilter.ALL || toolsFilter == MainActivity.ToolsFilter.ZAKAT) addCard(buildZakatCard())
    if (toolsFilter == MainActivity.ToolsFilter.ALL || toolsFilter == MainActivity.ToolsFilter.LOAN) addCard(buildLoanCard())
    if (toolsFilter == MainActivity.ToolsFilter.ALL || toolsFilter == MainActivity.ToolsFilter.DATE) addCard(buildDateDurationCard())
    if (toolsFilter == MainActivity.ToolsFilter.ALL || toolsFilter == MainActivity.ToolsFilter.TIP) addCard(buildBillSplitCard())
    if (toolsFilter == MainActivity.ToolsFilter.ALL || toolsFilter == MainActivity.ToolsFilter.PERCENT) {
        addCard(buildPercentOfCard())
        addCard(buildPercentChangeCard())
        addCard(buildDiscountVatCard())
    }
    if (toolsFilter == MainActivity.ToolsFilter.ALL || toolsFilter == MainActivity.ToolsFilter.BMI) addCard(buildBmiCard())
    if (toolsFilter == MainActivity.ToolsFilter.ALL || toolsFilter == MainActivity.ToolsFilter.PROG) addCard(buildProgrammerCard())
    if (toolsFilter == MainActivity.ToolsFilter.ALL || toolsFilter == MainActivity.ToolsFilter.EQ) addCard(buildEquationCard())

    scroll.addView(col)
    return scroll
}

// ------------------------------------------------------------------ ZAKAT CALCULATOR

private fun MainActivity.buildZakatCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.zakat_title), p, 15.5f, bold = true))

    val nisabRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(
            SahlUi.chip(this@buildZakatCard, getString(R.string.zakat_nisab_gold), p, selected = zakatNisabGold) {
                zakatNisabGold = true; renderActiveTab()
            },
        )
        addView(
            SahlUi.chip(this@buildZakatCard, getString(R.string.zakat_nisab_silver), p, selected = !zakatNisabGold) {
                zakatNisabGold = false; renderActiveTab()
            },
            lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildZakatCard, 8)),
        )
    }
    card.addView(nisabRow, lp(top = dp(this, 10)))

    val cashField = SahlUi.numberField(this, "0", p).apply { setText(zakatCash) }
    val goldGramsField = SahlUi.numberField(this, "0", p).apply { setText(zakatGoldGrams) }
    val goldPriceField = SahlUi.numberField(this, "85", p).apply { setText(zakatGoldPrice24k) }
    val silverPriceField = SahlUi.numberField(this, "1", p).apply { setText(zakatSilverPrice) }
    val invField = SahlUi.numberField(this, "0", p).apply { setText(zakatInvestments) }
    val debtsField = SahlUi.numberField(this, "0", p).apply { setText(zakatDebts) }

    card.addView(labeledInput(getString(R.string.zakat_cash), cashField), lp(top = dp(this, 10)))

    val goldRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(labeledInput(getString(R.string.zakat_gold_grams), goldGramsField), lp(0, WRAP_CONTENT, 1f))
        val priceLabel = if (zakatNisabGold) R.string.zakat_gold_price else R.string.zakat_silver_price
        val priceField = if (zakatNisabGold) goldPriceField else silverPriceField
        addView(labeledInput(getString(priceLabel), priceField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildZakatCard, 10)))
    }
    card.addView(goldRow, lp(top = dp(this, 10)))

    if (!zakatNisabGold) {
        card.addView(labeledInput(getString(R.string.zakat_gold_price), goldPriceField), lp(top = dp(this, 10)))
    }

    val karatChips = mutableListOf<TextView>()
    val karatRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    val karatLabels = listOf(GoldKarat.K24 to "24K", GoldKarat.K22 to "22K", GoldKarat.K21 to "21K", GoldKarat.K18 to "18K")
    lateinit var updateZakat: () -> Unit
    karatLabels.forEachIndexed { idx, (k, lbl) ->
        val chip = SahlUi.chip(this, lbl, p, selected = zakatGoldKarat == k) {
            haptic(karatRow)
            zakatGoldKarat = k
            karatLabels.forEachIndexed { i, (kk, _) -> updateChipStyle(karatChips[i], kk == k) }
            updateZakat()
        }
        karatChips.add(chip)
        karatRow.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (idx > 0) dp(this, 6) else 0))
    }
    card.addView(karatRow, lp(top = dp(this, 8)))

    val invDebtRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(labeledInput(getString(R.string.zakat_investments), invField), lp(0, WRAP_CONTENT, 1f))
        addView(labeledInput(getString(R.string.zakat_debts), debtsField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildZakatCard, 10)))
    }
    card.addView(invDebtRow, lp(top = dp(this, 10)))

    val statusPill = TextView(this).apply {
        textSize = 12.5f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(this@buildZakatCard, 12), dp(this@buildZakatCard, 5), dp(this@buildZakatCard, 12), dp(this@buildZakatCard, 5))
    }
    val goldValOut = resultValueText(14f, p.ink)
    val netOut = resultValueText(14f, p.ink)
    val nisabOut = resultValueText(14f, p.muted)
    val zakatOut = resultValueText(26f, p.accent)

    card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
    card.addView(statusPill, lp(WRAP_CONTENT, WRAP_CONTENT, bottom = dp(this, 8)))
    card.addView(summaryLine(getString(R.string.zakat_gold_value), goldValOut))
    card.addView(summaryLine(getString(R.string.zakat_net_wealth), netOut), lp(top = dp(this, 4)))
    card.addView(summaryLine(getString(R.string.zakat_nisab_threshold), nisabOut), lp(top = dp(this, 4)))
    card.addView(resultRowWithCopy(getString(R.string.zakat_payable), zakatOut), lp(top = dp(this, 10)))

    updateZakat = {
        val r = ZakatCalculator.calculate(
            cash = parseDecimal(zakatCash) ?: BigDecimal.ZERO,
            goldGrams = parseDecimal(zakatGoldGrams) ?: BigDecimal.ZERO,
            goldKarat = zakatGoldKarat,
            goldPricePerGram24k = parseDecimal(zakatGoldPrice24k) ?: BigDecimal.ZERO,
            investments = parseDecimal(zakatInvestments) ?: BigDecimal.ZERO,
            debts = parseDecimal(zakatDebts) ?: BigDecimal.ZERO,
            silverPricePerGram = parseDecimal(zakatSilverPrice) ?: BigDecimal.ZERO,
            nisabBasis = if (zakatNisabGold) NisabBasis.GOLD_85G else NisabBasis.SILVER_595G,
        )
        goldValOut.text = NumeralFormatter.formatMoney(r.goldValue, numeralStyle)
        netOut.text = NumeralFormatter.formatMoney(r.netWealth, numeralStyle)
        nisabOut.text = NumeralFormatter.formatMoney(r.nisabThreshold, numeralStyle)
        zakatOut.text = NumeralFormatter.formatMoney(r.zakatPayable, numeralStyle)
        zakatOut.setTextColor(if (r.isDue) p.accent else p.muted)
        if (r.isDue) {
            statusPill.text = getString(R.string.zakat_due)
            statusPill.setTextColor(p.accent)
            statusPill.background = SahlUi.shape(p.accentSoft, dp(this, 14), dp(this, 1), p.accent)
        } else {
            statusPill.text = getString(R.string.zakat_below_nisab)
            statusPill.setTextColor(p.gold)
            statusPill.background = SahlUi.shape(p.surfaceAlt, dp(this, 14), dp(this, 1), p.gold)
        }
    }
    updateZakat()
    watch(cashField) { zakatCash = it; updateZakat() }
    watch(goldGramsField) { zakatGoldGrams = it; updateZakat() }
    watch(goldPriceField) { zakatGoldPrice24k = it; updateZakat() }
    watch(silverPriceField) { zakatSilverPrice = it; updateZakat() }
    watch(invField) { zakatInvestments = it; updateZakat() }
    watch(debtsField) { zakatDebts = it; updateZakat() }
    return card
}

// ------------------------------------------------------------------ BMI & BODY HEALTH

private fun MainActivity.buildBmiCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.bmi_title), p, 15.5f, bold = true))

    val unitRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(
            SahlUi.chip(this@buildBmiCard, getString(R.string.bmi_metric), p, selected = bmiMetric) {
                bmiMetric = true; renderActiveTab()
            },
        )
        addView(
            SahlUi.chip(this@buildBmiCard, getString(R.string.bmi_imperial), p, selected = !bmiMetric) {
                bmiMetric = false; renderActiveTab()
            },
            lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildBmiCard, 8)),
        )
    }
    card.addView(unitRow, lp(top = dp(this, 10)))

    val weightField = SahlUi.numberField(this, "0", p).apply { setText(bmiWeightText) }
    val heightCmField = SahlUi.numberField(this, "175", p).apply { setText(bmiHeightCmText) }
    val heightFtField = SahlUi.numberField(this, "5", p).apply { setText(bmiHeightFtText) }
    val heightInField = SahlUi.numberField(this, "9", p).apply { setText(bmiHeightInText) }

    if (bmiMetric) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(labeledInput(getString(R.string.bmi_weight_kg), weightField), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput(getString(R.string.bmi_height_cm), heightCmField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildBmiCard, 10)))
        }
        card.addView(row, lp(top = dp(this, 10)))
    } else {
        card.addView(labeledInput(getString(R.string.bmi_weight_lb), weightField), lp(top = dp(this, 10)))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(labeledInput(getString(R.string.bmi_height_ft), heightFtField), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput(getString(R.string.bmi_height_in), heightInField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildBmiCard, 10)))
        }
        card.addView(row, lp(top = dp(this, 10)))
    }

    val ageField = SahlUi.numberField(this, "30", p).apply { setText(bmiAgeText) }
    val maleChip = SahlUi.chip(this, getString(R.string.bmi_male), p, selected = bmiMale) {}
    val femaleChip = SahlUi.chip(this, getString(R.string.bmi_female), p, selected = !bmiMale) {}
    val bmrInputs = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.BOTTOM
        addView(labeledInput(getString(R.string.bmi_age), ageField), lp(0, WRAP_CONTENT, 1f))
        val genderRow = LinearLayout(this@buildBmiCard).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(maleChip)
            addView(femaleChip, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildBmiCard, 6)))
        }
        addView(genderRow, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildBmiCard, 10)))
    }
    card.addView(bmrInputs, lp(top = dp(this, 10)))

    val bmiOut = resultValueText(30f, p.accent)
    val badge = TextView(this).apply {
        textSize = 12.5f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(this@buildBmiCard, 12), dp(this@buildBmiCard, 4), dp(this@buildBmiCard, 12), dp(this@buildBmiCard, 4))
    }
    val topOut = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(bmiOut, lp(0, WRAP_CONTENT, 1f))
        addView(badge, lp(WRAP_CONTENT, WRAP_CONTENT, end = dp(this@buildBmiCard, 8)))
        addView(
            SahlUi.iconButton(this@buildBmiCard, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                haptic(this)
                val t = bmiOut.text?.toString().orEmpty()
                if (t.isNotEmpty() && t != "—") copyText(t)
            },
        )
    }

    // 4-segment visual BMI bar with white indicator dot
    val barContainer = FrameLayout(this).apply {
        layoutDirection = View.LAYOUT_DIRECTION_LTR
    }
    val segments = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        addView(View(this@buildBmiCard).apply { background = SahlUi.shape(0xFF4A90E2.toInt(), dp(this@buildBmiCard, 4)) }, lp(0, dp(this@buildBmiCard, 10), 1f, end = dp(this@buildBmiCard, 2)))
        addView(View(this@buildBmiCard).apply { background = SahlUi.shape(p.accent, dp(this@buildBmiCard, 4)) }, lp(0, dp(this@buildBmiCard, 10), 1.3f, end = dp(this@buildBmiCard, 2)))
        addView(View(this@buildBmiCard).apply { background = SahlUi.shape(p.gold, dp(this@buildBmiCard, 4)) }, lp(0, dp(this@buildBmiCard, 10), 1f, end = dp(this@buildBmiCard, 2)))
        addView(View(this@buildBmiCard).apply { background = SahlUi.shape(p.red, dp(this@buildBmiCard, 4)) }, lp(0, dp(this@buildBmiCard, 10), 1.2f))
    }
    val dotSize = dp(this, 14)
    val indicatorDot = View(this).apply {
        background = SahlUi.oval(Color.WHITE, dp(this@buildBmiCard, 2), p.bg)
    }
    barContainer.addView(segments, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_VERTICAL))
    barContainer.addView(indicatorDot, FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER_VERTICAL or Gravity.START))

    val rangeOut = resultValueText(14f, p.ink)
    val bmrOut = resultValueText(14f, p.gold)

    card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
    card.addView(topOut)
    card.addView(barContainer, lp(MATCH_PARENT, dp(this, 20), top = dp(this, 10), bottom = dp(this, 10)))
    card.addView(summaryLine(getString(R.string.bmi_healthy_range), rangeOut))
    card.addView(summaryLine(getString(R.string.bmi_bmr_label), bmrOut), lp(top = dp(this, 4)))

    fun update() {
        val (kg, cm) = if (bmiMetric) {
            (parseDecimal(bmiWeightText) ?: BigDecimal.ZERO) to (parseDecimal(bmiHeightCmText) ?: BigDecimal.ZERO)
        } else {
            HealthCalculator.imperialToMetric(
                parseDecimal(bmiWeightText) ?: BigDecimal.ZERO,
                parseDecimal(bmiHeightFtText) ?: BigDecimal.ZERO,
                parseDecimal(bmiHeightInText) ?: BigDecimal.ZERO,
            )
        }
        val res = HealthCalculator.calculateBmiMetric(kg, cm)
        if (res == null) {
            bmiOut.text = "—"
            badge.visibility = View.GONE
            indicatorDot.visibility = View.GONE
            rangeOut.text = "—"
            bmrOut.text = "—"
            return
        }
        val catColor = when (res.category) {
            BmiCategory.UNDERWEIGHT -> 0xFF4A90E2.toInt()
            BmiCategory.HEALTHY -> p.accent
            BmiCategory.OVERWEIGHT -> p.gold
            BmiCategory.OBESE -> p.red
        }
        val catLabel = getString(
            when (res.category) {
                BmiCategory.UNDERWEIGHT -> R.string.bmi_underweight
                BmiCategory.HEALTHY -> R.string.bmi_healthy
                BmiCategory.OVERWEIGHT -> R.string.bmi_overweight
                BmiCategory.OBESE -> R.string.bmi_obese
            },
        )
        bmiOut.text = NumeralFormatter.format(res.bmi, numeralStyle, grouping = false, maxFractionDigits = 1)
        bmiOut.setTextColor(catColor)
        badge.visibility = View.VISIBLE
        badge.text = catLabel
        badge.setTextColor(catColor)
        badge.background = SahlUi.shape(p.surfaceAlt, dp(this, 12), dp(this, 1), catColor)

        indicatorDot.visibility = View.VISIBLE
        barContainer.post {
            val usable = (barContainer.width - dotSize).coerceAtLeast(1)
            indicatorDot.translationX = usable * res.scaleProgress.coerceIn(0f, 1f)
        }

        val minStr = NumeralFormatter.format(res.healthyMinKg, numeralStyle, grouping = false, maxFractionDigits = 1)
        val maxStr = NumeralFormatter.format(res.healthyMaxKg, numeralStyle, grouping = false, maxFractionDigits = 1)
        rangeOut.text = getString(R.string.bmi_kg_range_fmt, minStr, maxStr)

        val age = parseDecimal(bmiAgeText)?.toInt() ?: 0
        val bmr = HealthCalculator.estimateBmr(kg, cm, age, bmiMale)
        bmrOut.text = if (bmr != null) {
            getString(R.string.bmi_bmr_fmt, NumeralFormatter.format(bmr, numeralStyle, grouping = true, maxFractionDigits = 0))
        } else "—"
    }

    maleChip.setOnClickListener {
        bmiMale = true
        updateChipStyle(maleChip, true)
        updateChipStyle(femaleChip, false)
        update()
    }
    femaleChip.setOnClickListener {
        bmiMale = false
        updateChipStyle(maleChip, false)
        updateChipStyle(femaleChip, true)
        update()
    }
    update()
    watch(weightField) { bmiWeightText = it; update() }
    watch(heightCmField) { bmiHeightCmText = it; update() }
    watch(heightFtField) { bmiHeightFtText = it; update() }
    watch(heightInField) { bmiHeightInText = it; update() }
    watch(ageField) { bmiAgeText = it; update() }
    return card
}

// ------------------------------------------------------------------ PROGRAMMER / BASE CONVERTER

private fun MainActivity.buildProgrammerCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.prog_title), p, 15.5f, bold = true))

    val radixChips = mutableListOf<TextView>()
    val radixRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    val radices = listOf(Radix.DEC to "DEC", Radix.HEX to "HEX", Radix.OCT to "OCT", Radix.BIN to "BIN")
    lateinit var updateProg: () -> Unit

    radices.forEachIndexed { idx, (r, lbl) ->
        val chip = SahlUi.chip(this, lbl, p, selected = progInputRadix == r) {
            haptic(radixRow)
            progInputRadix = r
            radices.forEachIndexed { i, (rr, _) -> updateChipStyle(radixChips[i], rr == r) }
            updateProg()
        }
        radixChips.add(chip)
        radixRow.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (idx > 0) dp(this, 6) else 0))
    }
    card.addView(radixRow, lp(top = dp(this, 10)))

    val inputField = SahlUi.textField(this, getString(R.string.prog_input_hint), p).apply {
        setText(progInputText)
        setSelection(text.length)
    }
    card.addView(inputField, lp(top = dp(this, 10)))

    val baseRows = LinkedHashMap<Radix, TextView>()
    radices.forEachIndexed { idx, (r, lbl) ->
        val valView = resultValueText(if (r == Radix.BIN) 13.5f else 15f, if (r == Radix.HEX) p.gold else p.ink).apply {
            text = "—"
            gravity = Gravity.END
        }
        baseRows[r] = valView
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(this@buildProgrammerCard, 8), dp(this@buildProgrammerCard, 8), dp(this@buildProgrammerCard, 8), dp(this@buildProgrammerCard, 8))
            background = SahlUi.ripple(SahlUi.shape(p.surfaceAlt, dp(this@buildProgrammerCard, 10)), p.gold, dp(this@buildProgrammerCard, 10))
            addView(SahlUi.label(this@buildProgrammerCard, lbl, p, 12.5f, bold = true, color = p.muted), lp(dp(this@buildProgrammerCard, 44), WRAP_CONTENT))
            addView(valView, lp(0, WRAP_CONTENT, 1f))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                val t = valView.text?.toString().orEmpty()
                if (t.isNotEmpty() && t != "—") {
                    haptic(this)
                    copyText(t)
                }
            }
        }
        card.addView(row, lp(top = if (idx == 0) dp(this, 10) else dp(this, 5)))
    }

    // Bitwise section
    card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
    card.addView(SahlUi.label(this, getString(R.string.prog_bitwise), p, 13f, bold = true, color = p.muted))

    val opBField = SahlUi.textField(this, getString(R.string.prog_operand_b), p).apply {
        setText(progOperandBText)
    }
    card.addView(opBField, lp(top = dp(this, 6)))

    val ops = listOf(
        BitwiseOp.AND to "AND",
        BitwiseOp.OR to "OR",
        BitwiseOp.XOR to "XOR",
        BitwiseOp.NOT to "NOT",
        BitwiseOp.SHL to "<<",
        BitwiseOp.SHR to ">>",
    )
    val opChips = mutableListOf<TextView>()
    val opScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
    val opRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    ops.forEachIndexed { idx, (op, lbl) ->
        val chip = SahlUi.chip(this, lbl, p, selected = progSelectedOp == op) {
            haptic(opRow)
            progSelectedOp = op
            ops.forEachIndexed { i, (oo, _) -> updateChipStyle(opChips[i], oo == op) }
            updateProg()
        }
        opChips.add(chip)
        opRow.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (idx > 0) dp(this, 6) else 0))
    }
    opScroll.addView(opRow)
    card.addView(opScroll, lp(top = dp(this, 8)))

    val bitwiseOut = resultValueText(14f, p.accent).apply {
        setPadding(dp(this@buildProgrammerCard, 4), dp(this@buildProgrammerCard, 8), dp(this@buildProgrammerCard, 4), 0)
    }
    card.addView(bitwiseOut)

    updateProg = {
        val parsed = BaseConverter.parse(progInputText, progInputRadix)
        if (parsed == null) {
            baseRows.values.forEach { it.text = "—" }
            bitwiseOut.text = if (progInputText.isBlank()) "—" else getString(R.string.prog_invalid)
            bitwiseOut.setTextColor(p.muted)
        } else {
            val repr = BaseConverter.formatAll(parsed)
            baseRows[Radix.DEC]?.text = repr.dec
            baseRows[Radix.HEX]?.text = repr.hex
            baseRows[Radix.OCT]?.text = repr.oct
            baseRows[Radix.BIN]?.text = repr.binGrouped

            val bRadix = if (progSelectedOp == BitwiseOp.SHL || progSelectedOp == BitwiseOp.SHR) Radix.DEC else progInputRadix
            val parsedB = BaseConverter.parse(progOperandBText, bRadix)
            val res = BaseConverter.bitwise(parsed, parsedB, progSelectedOp)
            if (res != null) {
                val br = BaseConverter.formatAll(res)
                bitwiseOut.text = "DEC ${br.dec}  ·  HEX ${br.hex}\nBIN ${br.binGrouped}"
                bitwiseOut.setTextColor(p.accent)
            } else {
                bitwiseOut.text = "—"
                bitwiseOut.setTextColor(p.muted)
            }
        }
    }
    updateProg()
    watch(inputField) { progInputText = it; updateProg() }
    watch(opBField) { progOperandBText = it; updateProg() }
    return card
}

// ------------------------------------------------------------------ EQUATION SOLVER

private fun MainActivity.buildEquationCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.eq_title), p, 15.5f, bold = true))

    val modeRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(
            SahlUi.chip(this@buildEquationCard, getString(R.string.eq_quadratic), p, selected = !eqLinearMode) {
                eqLinearMode = false; renderActiveTab()
            },
        )
        addView(
            SahlUi.chip(this@buildEquationCard, getString(R.string.eq_linear), p, selected = eqLinearMode) {
                eqLinearMode = true; renderActiveTab()
            },
            lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildEquationCard, 8)),
        )
    }
    card.addView(modeRow, lp(top = dp(this, 10)))

    if (!eqLinearMode) {
        card.addView(SahlUi.label(this, getString(R.string.eq_quad_hint), p, 12.5f, color = p.muted), lp(top = dp(this, 8)))
        val aField = SahlUi.numberField(this, "a", p).apply { setText(eqA) }
        val bField = SahlUi.numberField(this, "b", p).apply { setText(eqB) }
        val cField = SahlUi.numberField(this, "c", p).apply { setText(eqC) }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            addView(labeledInput("a", aField), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput("b", bField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildEquationCard, 8)))
            addView(labeledInput("c", cField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildEquationCard, 8)))
        }
        card.addView(row, lp(top = dp(this, 8)))

        val discOut = resultValueText(14f, p.muted)
        val vertexOut = resultValueText(14f, p.gold)
        val rootsOut = resultValueText(20f, p.accent)

        card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
        card.addView(resultRowWithCopy(getString(R.string.eq_roots), rootsOut))
        card.addView(summaryLine(getString(R.string.eq_discriminant), discOut), lp(top = dp(this, 6)))
        card.addView(summaryLine(getString(R.string.eq_vertex), vertexOut), lp(top = dp(this, 4)))

        fun update() {
            val a = parseDecimal(eqA)
            val b = parseDecimal(eqB)
            val c = parseDecimal(eqC)
            if (a == null || b == null || c == null) {
                rootsOut.text = "—"; discOut.text = "—"; vertexOut.text = "—"
                return
            }
            val fmt = { v: BigDecimal -> NumeralFormatter.format(v, numeralStyle, grouping = true, maxFractionDigits = 6) }
            when (val sol = EquationSolver.solveQuadratic(a, b, c)) {
                is QuadraticSolution.NotQuadratic -> {
                    rootsOut.text = sol.linearRoot?.let { "x = ${fmt(it)}" } ?: getString(R.string.eq_no_solution)
                    discOut.text = "—"
                    vertexOut.text = "—"
                }
                is QuadraticSolution.TwoRealRoots -> {
                    rootsOut.text = "x₁ = ${fmt(sol.x1)}\nx₂ = ${fmt(sol.x2)}"
                    discOut.text = fmt(sol.discriminant)
                    vertexOut.text = "(${fmt(sol.vertexX)}, ${fmt(sol.vertexY)})"
                }
                is QuadraticSolution.OneRealRoot -> {
                    rootsOut.text = "x = ${fmt(sol.x)}"
                    discOut.text = fmt(sol.discriminant)
                    vertexOut.text = "(${fmt(sol.vertexX)}, ${fmt(sol.vertexY)})"
                }
                is QuadraticSolution.ComplexRoots -> {
                    rootsOut.text = "${fmt(sol.realPart)} ± ${fmt(sol.imagPart)}i"
                    discOut.text = fmt(sol.discriminant)
                    vertexOut.text = "(${fmt(sol.vertexX)}, ${fmt(sol.vertexY)})"
                }
            }
        }
        update()
        watch(aField) { eqA = it; update() }
        watch(bField) { eqB = it; update() }
        watch(cField) { eqC = it; update() }
    } else {
        card.addView(SahlUi.label(this, getString(R.string.eq_linear_hint), p, 12.5f, color = p.muted), lp(top = dp(this, 8)))
        val a1f = SahlUi.numberField(this, "a₁", p).apply { setText(eqA1) }
        val b1f = SahlUi.numberField(this, "b₁", p).apply { setText(eqB1) }
        val c1f = SahlUi.numberField(this, "c₁", p).apply { setText(eqC1) }
        val a2f = SahlUi.numberField(this, "a₂", p).apply { setText(eqA2) }
        val b2f = SahlUi.numberField(this, "b₂", p).apply { setText(eqB2) }
        val c2f = SahlUi.numberField(this, "c₂", p).apply { setText(eqC2) }

        val r1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            addView(labeledInput("a₁", a1f), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput("b₁", b1f), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildEquationCard, 8)))
            addView(labeledInput("c₁", c1f), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildEquationCard, 8)))
        }
        val r2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            addView(labeledInput("a₂", a2f), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput("b₂", b2f), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildEquationCard, 8)))
            addView(labeledInput("c₂", c2f), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildEquationCard, 8)))
        }
        card.addView(r1, lp(top = dp(this, 8)))
        card.addView(r2, lp(top = dp(this, 8)))

        val solOut = resultValueText(22f, p.accent)
        card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
        card.addView(resultRowWithCopy(getString(R.string.eq_solution), solOut))

        fun update() {
            val a1 = parseDecimal(eqA1); val b1 = parseDecimal(eqB1); val c1 = parseDecimal(eqC1)
            val a2 = parseDecimal(eqA2); val b2 = parseDecimal(eqB2); val c2 = parseDecimal(eqC2)
            if (a1 == null || b1 == null || c1 == null || a2 == null || b2 == null || c2 == null) {
                solOut.text = "—"
                return
            }
            val fmt = { v: BigDecimal -> NumeralFormatter.format(v, numeralStyle, grouping = true, maxFractionDigits = 6) }
            when (val sol = EquationSolver.solveLinear2x2(a1, b1, c1, a2, b2, c2)) {
                is Linear2x2Solution.Unique -> {
                    solOut.text = "x = ${fmt(sol.x)}   y = ${fmt(sol.y)}"
                    solOut.setTextColor(p.accent)
                }
                is Linear2x2Solution.InfiniteSolutions -> {
                    solOut.text = getString(R.string.eq_infinite_solutions)
                    solOut.setTextColor(p.gold)
                }
                is Linear2x2Solution.NoSolution -> {
                    solOut.text = getString(R.string.eq_no_solution)
                    solOut.setTextColor(p.red)
                }
            }
        }
        update()
        watch(a1f) { eqA1 = it; update() }
        watch(b1f) { eqB1 = it; update() }
        watch(c1f) { eqC1 = it; update() }
        watch(a2f) { eqA2 = it; update() }
        watch(b2f) { eqB2 = it; update() }
        watch(c2f) { eqC2 = it; update() }
    }
    return card
}

// ------------------------------------------------------------------ DATE & DURATION (UPGRADED)

private fun MainActivity.buildDateDurationCard(): View {
    val ar = SahlUi.isArabic(this)
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.date_calc_title), p, 15.5f, bold = true))

    val modeRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(
            SahlUi.chip(this@buildDateDurationCard, getString(R.string.date_mode_between), p, selected = !dateModeAdd) {
                dateModeAdd = false; renderActiveTab()
            },
        )
        addView(
            SahlUi.chip(this@buildDateDurationCard, getString(R.string.date_mode_add), p, selected = dateModeAdd) {
                dateModeAdd = true; renderActiveTab()
            },
            lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildDateDurationCard, 8)),
        )
    }
    card.addView(modeRow, lp(top = dp(this, 10)))

    val fmt = DateTimeFormatter.ISO_LOCAL_DATE
    fun formatDateDisplay(d: LocalDate): String = NumeralFormatter.localizeDigits(d.format(fmt), numeralStyle)
    fun formatHijri(d: LocalDate): String = EverydayTools.toHijriDateString(d, ar, numeralStyle)

    if (!dateModeAdd) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(
                datePickerButton(getString(R.string.date_start), formatDateDisplay(dateStart), formatHijri(dateStart)) {
                    openDateSheet(getString(R.string.date_start), dateStart) { d -> dateStart = d; renderActiveTab() }
                },
                lp(0, WRAP_CONTENT, 1f),
            )
            addView(
                datePickerButton(getString(R.string.date_end), formatDateDisplay(dateEnd), formatHijri(dateEnd)) {
                    openDateSheet(getString(R.string.date_end), dateEnd) { d -> dateEnd = d; renderActiveTab() }
                },
                lp(0, WRAP_CONTENT, 1f, start = dp(this@buildDateDurationCard, 10)),
            )
        }
        card.addView(row, lp(top = dp(this, 12)))

        val res = EverydayTools.durationBetween(dateStart, dateEnd)
        val daysOut = resultValueText(26f, if (res.isNegative) p.red else p.accent)
        val sign = if (res.isNegative) "−" else ""
        daysOut.text = getString(R.string.date_total_days_fmt, sign + NumeralFormatter.localizeDigits(res.totalDays.toString(), numeralStyle))
        card.addView(resultRowWithCopy(getString(R.string.pct_result), daysOut), lp(top = dp(this, 12)))

        val weekend = if (dateWeekendFriSat) WeekendStyle.FRI_SAT else WeekendStyle.SAT_SUN
        val workdays = EverydayTools.countWorkdays(dateStart, dateEnd, weekend)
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
        val workText = getString(
            R.string.date_workdays_fmt,
            NumeralFormatter.localizeDigits(workdays.toString(), numeralStyle),
        )
        val pillsScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val pills = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(SahlUi.chip(this@buildDateDurationCard, workText, p, selected = true) {})
            addView(
                SahlUi.chip(
                    this@buildDateDurationCard,
                    getString(if (dateWeekendFriSat) R.string.date_weekend_fri_sat else R.string.date_weekend_sat_sun),
                    p,
                    selected = false,
                ) {
                    haptic(this)
                    dateWeekendFriSat = !dateWeekendFriSat
                    renderActiveTab()
                },
                lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildDateDurationCard, 6)),
            )
            addView(SahlUi.chip(this@buildDateDurationCard, weeksText, p, selected = false) {}, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildDateDurationCard, 6)))
            addView(SahlUi.chip(this@buildDateDurationCard, ymdText, p, selected = false) {}, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildDateDurationCard, 6)))
        }
        pillsScroll.addView(pills)
        card.addView(pillsScroll, lp(top = dp(this, 8)))
    } else {
        card.addView(
            datePickerButton(getString(R.string.date_base), formatDateDisplay(dateBase), formatHijri(dateBase)) {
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
                SahlUi.chip(this@buildDateDurationCard, NumeralFormatter.localizeDigits(off, numeralStyle), p, selected = false) {
                    haptic(quickOffsets)
                    val clean = off.removePrefix("+")
                    dateOffsetText = clean
                    offsetField.setText(clean)
                },
                lp(WRAP_CONTENT, WRAP_CONTENT, start = if (i > 0) dp(this@buildDateDurationCard, 6) else 0),
            )
        }
        card.addView(quickOffsets, lp(top = dp(this, 8)))

        val outView = resultValueText(26f, p.accent)
        val hijriOut = SahlUi.label(this, "", p, 12.5f, color = p.gold)
        card.addView(resultRowWithCopy(getString(R.string.date_result_date), outView), lp(top = dp(this, 12)))
        card.addView(hijriOut, lp(top = dp(this, 2)))

        fun updateOffset() {
            val n = parseDecimal(dateOffsetText)?.toLong()
            if (n != null) {
                val target = EverydayTools.addDays(dateBase, n)
                outView.text = formatDateDisplay(target)
                hijriOut.text = formatHijri(target)
            } else {
                outView.text = "—"
                hijriOut.text = ""
            }
        }
        updateOffset()
        watch(offsetField) { dateOffsetText = it; updateOffset() }
    }
    return card
}

private fun MainActivity.datePickerButton(caption: String, dateText: String, hijriText: String, onClick: () -> Unit): LinearLayout {
    val r = dp(this, 14)
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = SahlUi.ripple(SahlUi.shape(p.surfaceAlt, r, dp(this@datePickerButton, 1), p.ring), p.gold, r)
        setPadding(dp(this@datePickerButton, 12), dp(this@datePickerButton, 8), dp(this@datePickerButton, 10), dp(this@datePickerButton, 8))
        addView(SahlUi.label(this@datePickerButton, caption, p, 11f, color = p.muted))
        val row = LinearLayout(this@datePickerButton).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                SahlUi.label(this@datePickerButton, dateText, p, 14.5f, bold = true).apply {
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    textDirection = View.TEXT_DIRECTION_LTR
                },
                lp(0, WRAP_CONTENT, 1f),
            )
            addView(SahlUi.icon(this@datePickerButton, R.drawable.ic_calendar, p.accent, 18))
        }
        addView(row, lp(top = dp(this@datePickerButton, 3)))
        addView(SahlUi.label(this@datePickerButton, hijriText, p, 11f, color = p.gold).apply { maxLines = 1 }, lp(top = dp(this@datePickerButton, 2)))
        isClickable = true
        isFocusable = true
        setOnClickListener { haptic(this); onClick() }
    }
}

private fun MainActivity.openDateSheet(title: String, initial: LocalDate, onPick: (LocalDate) -> Unit) {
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

// ------------------------------------------------------------------ BILL SPLIT, TAX & TIP (UPGRADED)

private fun MainActivity.buildBillSplitCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.bill_title), p, 15.5f, bold = true))

    val totalField = SahlUi.numberField(this, getString(R.string.bill_total), p).apply { setText(billTotalText) }
    val taxField = SahlUi.numberField(this, getString(R.string.bill_tax_pct), p).apply { setText(billTaxPctText) }
    val tipField = SahlUi.numberField(this, getString(R.string.bill_tip_pct), p).apply { setText(billTipPctText) }

    card.addView(labeledInput(getString(R.string.bill_total), totalField), lp(top = dp(this, 10)))
    val row1 = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(labeledInput(getString(R.string.bill_tax_pct), taxField), lp(0, WRAP_CONTENT, 1f))
        addView(labeledInput(getString(R.string.bill_tip_pct), tipField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildBillSplitCard, 10)))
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
        minWidth = dp(this@buildBillSplitCard, 36)
    }
    val roundUpChip = SahlUi.chip(this, getString(R.string.bill_round_up), p, selected = billRoundUp) {}
    val peopleRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(SahlUi.label(this@buildBillSplitCard, getString(R.string.bill_people), p, 13.5f, color = p.muted), lp(0, WRAP_CONTENT, 1f))
        addView(roundUpChip, lp(WRAP_CONTENT, WRAP_CONTENT, end = dp(this@buildBillSplitCard, 10)))
        addView(SahlUi.chip(this@buildBillSplitCard, "−", p, selected = false) {})
        addView(peopleCountLabel, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildBillSplitCard, 8), end = dp(this@buildBillSplitCard, 8)))
        addView(SahlUi.chip(this@buildBillSplitCard, "+", p, selected = false) {})
    }
    card.addView(peopleRow, lp(top = dp(this, 10)))

    val taxOut = resultValueText(14f, p.muted)
    val tipOut = resultValueText(14f, p.muted)
    val totalOut = resultValueText(14.5f, p.ink)
    val perPersonOut = resultValueText(26f, p.accent)

    card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
    card.addView(summaryLine(getString(R.string.bill_tax_amount), taxOut))
    card.addView(summaryLine(getString(R.string.bill_tip_amount), tipOut), lp(top = dp(this, 4)))
    card.addView(summaryLine(getString(R.string.bill_grand_total), totalOut), lp(top = dp(this, 4)))
    card.addView(resultRowWithCopy(getString(R.string.bill_per_person), perPersonOut), lp(top = dp(this, 10)))

    fun update() {
        val bill = parseDecimal(billTotalText)
        val tax = parseDecimal(billTaxPctText) ?: BigDecimal.ZERO
        val tip = parseDecimal(billTipPctText) ?: BigDecimal.ZERO
        if (bill == null) {
            taxOut.text = "—"; tipOut.text = "—"; totalOut.text = "—"; perPersonOut.text = "—"
            return
        }
        val r = EverydayTools.calculateBillSplitExtended(bill, tax, tip, billPeople, billRoundUp)
        taxOut.text = NumeralFormatter.formatMoney(r.taxAmount, numeralStyle)
        tipOut.text = NumeralFormatter.formatMoney(r.tipAmount, numeralStyle)
        totalOut.text = NumeralFormatter.formatMoney(r.grandTotal, numeralStyle)
        val shownPer = if (billRoundUp) r.roundedPerPerson else r.perPerson
        perPersonOut.text = NumeralFormatter.formatMoney(shownPer, numeralStyle)
    }
    update()
    watch(totalField) { billTotalText = it; update() }
    watch(taxField) { billTaxPctText = it; update() }
    watch(tipField) { billTipPctText = it; syncTipChips(it); update() }
    roundUpChip.setOnClickListener {
        haptic(it)
        billRoundUp = !billRoundUp
        updateChipStyle(roundUpChip, billRoundUp)
        update()
    }
    peopleRow.getChildAt(2).setOnClickListener {
        if (billPeople > 1) {
            haptic(it)
            billPeople--
            peopleCountLabel.text = NumeralFormatter.localizeDigits(billPeople.toString(), numeralStyle)
            update()
        }
    }
    peopleRow.getChildAt(4).setOnClickListener {
        haptic(it)
        billPeople++
        peopleCountLabel.text = NumeralFormatter.localizeDigits(billPeople.toString(), numeralStyle)
        update()
    }
    return card
}

// ------------------------------------------------------------------ LOAN / INSTALLMENT (UPGRADED)

private fun MainActivity.buildLoanCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.loan_title), p, 15.5f, bold = true))

    val reducingChip = SahlUi.chip(this, getString(R.string.loan_reducing), p, selected = !loanFlatMode) {}
    val flatChip = SahlUi.chip(this, getString(R.string.loan_flat), p, selected = loanFlatMode) {}
    val modeRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(reducingChip)
        addView(flatChip, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildLoanCard, 8)))
    }
    card.addView(modeRow, lp(top = dp(this, 10)))

    val principalField = SahlUi.numberField(this, getString(R.string.loan_principal), p).apply { setText(loanPrincipalText) }
    val downField = SahlUi.numberField(this, getString(R.string.loan_down_payment), p).apply { setText(loanDownPaymentText) }
    val rateField = SahlUi.numberField(this, getString(R.string.loan_rate), p).apply { setText(loanRateText) }
    val monthsField = SahlUi.numberField(this, getString(R.string.loan_months), p).apply { setText(loanMonthsText) }

    val row1 = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(labeledInput(getString(R.string.loan_principal), principalField), lp(0, WRAP_CONTENT, 1.2f))
        addView(labeledInput(getString(R.string.loan_down_payment), downField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildLoanCard, 10)))
    }
    card.addView(row1, lp(top = dp(this, 10)))

    val row2 = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(labeledInput(getString(R.string.loan_rate), rateField), lp(0, WRAP_CONTENT, 1f))
        addView(labeledInput(getString(R.string.loan_months), monthsField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildLoanCard, 10)))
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
    val financedOut = resultValueText(14f, p.ink)
    val interestOut = resultValueText(14.5f, p.gold)
    val totalOut = resultValueText(14.5f, p.ink)

    val principalBar = View(this).apply { background = SahlUi.shape(p.accent, dp(this@buildLoanCard, 4)) }
    val interestBar = View(this).apply { background = SahlUi.shape(p.gold, dp(this@buildLoanCard, 4)) }
    val splitBar = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        addView(principalBar, LinearLayout.LayoutParams(0, dp(this@buildLoanCard, 8), 0.8f))
        addView(interestBar, LinearLayout.LayoutParams(0, dp(this@buildLoanCard, 8), 0.2f).apply { marginStart = dp(this@buildLoanCard, 2) })
    }
    val principalPctLabel = SahlUi.label(this, "", p, 11.5f, color = p.accent)
    val interestPctLabel = SahlUi.label(this, "", p, 11.5f, color = p.gold)
    val legendRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(View(this@buildLoanCard).apply { background = SahlUi.oval(p.accent) }, lp(dp(this@buildLoanCard, 7), dp(this@buildLoanCard, 7), end = dp(this@buildLoanCard, 5)))
        addView(principalPctLabel, lp(0, WRAP_CONTENT, 1f))
        addView(View(this@buildLoanCard).apply { background = SahlUi.oval(p.gold) }, lp(dp(this@buildLoanCard, 7), dp(this@buildLoanCard, 7), end = dp(this@buildLoanCard, 5)))
        addView(interestPctLabel)
    }

    var latestDetailed: DetailedLoanResult? = null
    val scheduleBtn = SahlUi.pillButton(this, getString(R.string.loan_view_schedule), primary = false, p = p) {
        latestDetailed?.let { openAmortizationSheet(it) }
    }

    card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
    card.addView(resultRowWithCopy(getString(R.string.loan_monthly), monthlyOut))
    card.addView(splitBar, lp(top = dp(this, 10), bottom = dp(this, 6)))
    card.addView(legendRow, lp(bottom = dp(this, 8)))
    card.addView(summaryLine(getString(R.string.loan_financed), financedOut))
    card.addView(summaryLine(getString(R.string.loan_total_interest), interestOut), lp(top = dp(this, 4)))
    card.addView(summaryLine(getString(R.string.loan_total_payment), totalOut), lp(top = dp(this, 4)))
    card.addView(scheduleBtn, lp(MATCH_PARENT, WRAP_CONTENT, top = dp(this, 12)))

    fun update() {
        val price = parseDecimal(loanPrincipalText)
        val down = parseDecimal(loanDownPaymentText) ?: BigDecimal.ZERO
        val rate = parseDecimal(loanRateText) ?: BigDecimal.ZERO
        val months = parseDecimal(loanMonthsText)?.toInt() ?: 0
        if (price == null || months <= 0) {
            latestDetailed = null
            monthlyOut.text = "—"; financedOut.text = "—"; interestOut.text = "—"; totalOut.text = "—"
            principalPctLabel.text = ""; interestPctLabel.text = ""
            scheduleBtn.isEnabled = false
            return
        }
        val d = EverydayTools.calculateLoanDetailed(
            price = price,
            downPayment = down,
            annualRatePercent = rate,
            months = months,
            rateType = if (loanFlatMode) LoanRateType.FLAT else LoanRateType.REDUCING,
        )
        latestDetailed = d
        scheduleBtn.isEnabled = d.schedule.isNotEmpty()
        val r = d.summary
        monthlyOut.text = NumeralFormatter.formatMoney(r.monthlyPayment, numeralStyle)
        financedOut.text = NumeralFormatter.formatMoney(d.financedPrincipal, numeralStyle)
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

    reducingChip.setOnClickListener {
        haptic(it)
        loanFlatMode = false
        updateChipStyle(reducingChip, true)
        updateChipStyle(flatChip, false)
        update()
    }
    flatChip.setOnClickListener {
        haptic(it)
        loanFlatMode = true
        updateChipStyle(reducingChip, false)
        updateChipStyle(flatChip, true)
        update()
    }

    update()
    watch(principalField) { loanPrincipalText = it; update() }
    watch(downField) { loanDownPaymentText = it; update() }
    watch(rateField) { loanRateText = it; update() }
    watch(monthsField) { loanMonthsText = it; syncMonthChips(it); update() }
    return card
}

private fun MainActivity.openAmortizationSheet(detailed: DetailedLoanResult) {
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    fun tableRow(m: String, pr: String, intr: String, bal: String, header: Boolean): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(dp(this@openAmortizationSheet, 4), dp(this@openAmortizationSheet, 7), dp(this@openAmortizationSheet, 4), dp(this@openAmortizationSheet, 7))
            val color = if (header) p.muted else p.ink
            val sz = if (header) 11.5f else 12.5f
            addView(SahlUi.label(this@openAmortizationSheet, m, p, sz, bold = header, color = color), lp(0, WRAP_CONTENT, 0.55f))
            addView(SahlUi.label(this@openAmortizationSheet, pr, p, sz, bold = header, color = if (header) color else p.accent).apply { gravity = Gravity.END }, lp(0, WRAP_CONTENT, 1.15f))
            addView(SahlUi.label(this@openAmortizationSheet, intr, p, sz, bold = header, color = if (header) color else p.gold).apply { gravity = Gravity.END }, lp(0, WRAP_CONTENT, 1f))
            addView(SahlUi.label(this@openAmortizationSheet, bal, p, sz, bold = header, color = color).apply { gravity = Gravity.END }, lp(0, WRAP_CONTENT, 1.2f))
        }

    col.addView(
        tableRow(
            getString(R.string.loan_col_month),
            getString(R.string.loan_col_principal),
            getString(R.string.loan_col_interest),
            getString(R.string.loan_col_balance),
            header = true,
        ),
    )
    col.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1)))

    detailed.schedule.forEachIndexed { idx, row ->
        if (idx > 0) col.addView(View(this).apply { setBackgroundColor(p.ring); alpha = 0.45f }, lp(MATCH_PARENT, dp(this, 1)))
        col.addView(
            tableRow(
                NumeralFormatter.localizeDigits(row.month.toString(), numeralStyle),
                NumeralFormatter.formatMoney(row.principalPart, numeralStyle),
                NumeralFormatter.formatMoney(row.interestPart, numeralStyle),
                NumeralFormatter.formatMoney(row.remainingBalance, numeralStyle),
                header = false,
            ),
        )
    }

    SahlUi.bottomSheet(this, getString(R.string.loan_schedule_title), col)
}

// ------------------------------------------------------------------ PERCENTAGE & DISCOUNT/VAT (UPGRADED)

private fun MainActivity.buildPercentOfCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.pct_of_title), p, 15.5f, bold = true))

    val pctField = SahlUi.numberField(this, getString(R.string.pct_percent), p).apply { setText(pctOfPercent) }
    val baseField = SahlUi.numberField(this, getString(R.string.pct_base), p).apply { setText(pctOfBase) }
    val inputs = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(labeledInput(getString(R.string.pct_percent), pctField), lp(0, WRAP_CONTENT, 1f))
        addView(labeledInput(getString(R.string.pct_base), baseField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildPercentOfCard, 10)))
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

private fun MainActivity.buildPercentChangeCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.pct_change_title), p, 15.5f, bold = true))

    val fromField = SahlUi.numberField(this, getString(R.string.pct_from), p).apply { setText(chgFrom) }
    val toField = SahlUi.numberField(this, getString(R.string.pct_to), p).apply { setText(chgTo) }
    val inputs = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(labeledInput(getString(R.string.pct_from), fromField), lp(0, WRAP_CONTENT, 1f))
        addView(labeledInput(getString(R.string.pct_to), toField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildPercentChangeCard, 10)))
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

private fun MainActivity.buildDiscountVatCard(): View {
    val card = SahlUi.card(this, p, 16)
    card.addView(SahlUi.label(this, getString(R.string.discount_title), p, 15.5f, bold = true))

    val modeRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(
            SahlUi.chip(this@buildDiscountVatCard, getString(R.string.vat_mode_add), p, selected = !vatReverseMode) {
                vatReverseMode = false; renderActiveTab()
            },
        )
        addView(
            SahlUi.chip(this@buildDiscountVatCard, getString(R.string.vat_mode_reverse), p, selected = vatReverseMode) {
                vatReverseMode = true; renderActiveTab()
            },
            lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildDiscountVatCard, 8)),
        )
    }
    card.addView(modeRow, lp(top = dp(this, 10)))

    val priceLabel = if (vatReverseMode) R.string.vat_gross_price else R.string.original_price
    val priceField = SahlUi.numberField(this, getString(priceLabel), p).apply { setText(discPrice) }
    val discField = SahlUi.numberField(this, getString(R.string.discount_pct), p).apply { setText(discPct) }
    val vatField = SahlUi.numberField(this, getString(R.string.vat_pct), p).apply { setText(vatPct) }

    card.addView(labeledInput(getString(priceLabel), priceField), lp(top = dp(this, 10)))
    val row2 = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        if (!vatReverseMode) {
            addView(labeledInput(getString(R.string.discount_pct), discField), lp(0, WRAP_CONTENT, 1f))
            addView(labeledInput(getString(R.string.vat_pct), vatField), lp(0, WRAP_CONTENT, 1f, start = dp(this@buildDiscountVatCard, 10)))
        } else {
            addView(labeledInput(getString(R.string.vat_pct), vatField), lp(0, WRAP_CONTENT, 1f))
        }
    }
    card.addView(row2, lp(top = dp(this, 10)))

    // Quick VAT preset chips
    val vatPresets = listOf("0", "5", "14", "15", "20")
    val vatChips = mutableListOf<TextView>()
    val vatChipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    fun syncVatChips(current: String) {
        val clean = NumeralFormatter.toAsciiDigits(current).trim()
        vatPresets.forEachIndexed { i, v -> updateChipStyle(vatChips[i], clean == v) }
    }
    vatPresets.forEachIndexed { idx, v ->
        val chip = SahlUi.chip(this, NumeralFormatter.localizeDigits("$v%", numeralStyle), p, selected = vatPct == v) {
            haptic(vatChipRow)
            vatPct = v
            vatField.setText(v)
            syncVatChips(v)
        }
        vatChips.add(chip)
        vatChipRow.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (idx > 0) dp(this, 6) else 0))
    }
    card.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(vatChipRow) }, lp(top = dp(this, 8)))

    val savedOut = resultValueText(14.5f, p.green)
    val subOut = resultValueText(14.5f, p.ink)
    val vatOut = resultValueText(14.5f, p.muted)
    val finalOut = resultValueText(26f, p.accent)

    card.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 12), bottom = dp(this, 10)))
    if (!vatReverseMode) {
        card.addView(summaryLine(getString(R.string.discount_amount), savedOut))
        card.addView(summaryLine(getString(R.string.subtotal), subOut), lp(top = dp(this, 5)))
        card.addView(summaryLine(getString(R.string.vat_amount), vatOut), lp(top = dp(this, 5)))
        card.addView(resultRowWithCopy(getString(R.string.final_price), finalOut), lp(top = dp(this, 10)))
    } else {
        card.addView(summaryLine(getString(R.string.vat_amount), vatOut))
        card.addView(resultRowWithCopy(getString(R.string.vat_net_price), finalOut), lp(top = dp(this, 10)))
    }

    fun update() {
        val price = parseDecimal(discPrice)
        val disc = parseDecimal(discPct) ?: BigDecimal.ZERO
        val vat = parseDecimal(vatPct) ?: BigDecimal.ZERO
        if (price == null) {
            savedOut.text = "—"; subOut.text = "—"; vatOut.text = "—"; finalOut.text = "—"
            return
        }
        if (!vatReverseMode) {
            val r = PercentageCalculator.discountAndVat(price, disc, vat)
            savedOut.text = "−" + NumeralFormatter.formatMoney(r.discountAmount, numeralStyle)
            subOut.text = NumeralFormatter.formatMoney(r.subtotalAfterDiscount, numeralStyle)
            vatOut.text = "+" + NumeralFormatter.formatMoney(r.vatAmount, numeralStyle)
            finalOut.text = NumeralFormatter.formatMoney(r.finalPrice, numeralStyle)
        } else {
            val r = PercentageCalculator.reverseVat(price, vat)
            vatOut.text = NumeralFormatter.formatMoney(r.vatAmount, numeralStyle)
            finalOut.text = NumeralFormatter.formatMoney(r.netPrice, numeralStyle)
        }
    }
    update()
    watch(priceField) { discPrice = it; update() }
    watch(discField) { discPct = it; update() }
    watch(vatField) { vatPct = it; syncVatChips(it); update() }
    return card
}
