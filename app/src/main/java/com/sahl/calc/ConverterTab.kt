package com.sahl.calc

import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.sahl.calc.SahlUi.dp
import com.sahl.calc.SahlUi.lp

internal fun MainActivity.buildConverterTab(): View {
    val ar = SahlUi.isArabic(this)
    val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(this@buildConverterTab, 14), dp(this@buildConverterTab, 8), dp(this@buildConverterTab, 14), dp(this@buildConverterTab, 20))
    }

    // Universal Unit Search Bar
    val searchField = SahlUi.textField(this, getString(R.string.conv_search_hint), p).apply {
        setText(convSearchQuery)
        setSelection(text.length)
    }
    val searchRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(
            SahlUi.icon(this@buildConverterTab, R.drawable.ic_search, p.muted, 20),
            lp(dp(this@buildConverterTab, 20), dp(this@buildConverterTab, 20), end = dp(this@buildConverterTab, 8)),
        )
        addView(searchField, lp(0, WRAP_CONTENT, 1f))
    }
    col.addView(searchRow, lp(bottom = dp(this, 8)))

    val searchResultsBox = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        background = SahlUi.shape(p.surface, dp(this@buildConverterTab, 16), dp(this@buildConverterTab, 1), p.ring)
        setPadding(dp(this@buildConverterTab, 8), dp(this@buildConverterTab, 6), dp(this@buildConverterTab, 8), dp(this@buildConverterTab, 6))
    }
    col.addView(searchResultsBox, lp(bottom = dp(this, 10)))

    fun refreshSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchResultsBox.visibility = View.GONE
            searchResultsBox.removeAllViews()
            return
        }
        val matches = UnitConverter.searchUnits(trimmed, ar).take(12)
        searchResultsBox.removeAllViews()
        if (matches.isEmpty()) {
            searchResultsBox.visibility = View.GONE
            return
        }
        searchResultsBox.visibility = View.VISIBLE
        matches.forEachIndexed { idx, (cat, u) ->
            val uName = UnitConverter.unitName(u.symbol, ar)
            val catName = categoryLabel(cat)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(this@buildConverterTab, 8), dp(this@buildConverterTab, 8), dp(this@buildConverterTab, 8), dp(this@buildConverterTab, 8))
                background = SahlUi.ripple(null, p.gold, dp(this@buildConverterTab, 10))
                addView(
                    SahlUi.label(this@buildConverterTab, "${u.symbol} · $uName", p, 14f, bold = true),
                    lp(0, WRAP_CONTENT, 1f),
                )
                addView(SahlUi.label(this@buildConverterTab, catName, p, 12f, color = p.muted))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    haptic(this)
                    convCategory = cat
                    val uIdx = cat.units.indexOfFirst { it.symbol == u.symbol }.coerceAtLeast(0)
                    convFromIndex = uIdx
                    convToIndex = if (uIdx == 0 && cat.units.size > 1) 1 else 0
                    convSearchQuery = ""
                    renderActiveTab()
                }
            }
            if (idx > 0) searchResultsBox.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1)))
            searchResultsBox.addView(row)
        }
    }
    refreshSearch(convSearchQuery)
    watch(searchField) {
        convSearchQuery = it
        refreshSearch(it)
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
                    FavoriteConversionsStore.toggle(this@buildConverterTab, fav)
                    Toast.makeText(this@buildConverterTab, getString(R.string.pinned_removed), Toast.LENGTH_SHORT).show()
                    renderActiveTab()
                    true
                }
            }
            favRow.addView(chip, lp(WRAP_CONTENT, WRAP_CONTENT, start = if (i > 0) dp(this, 7) else 0))
        }
        favScroll.addView(favRow)
        col.addView(favScroll, lp(bottom = dp(this, 10)))
    }

    // Category pills (all 15 categories)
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
        addView(SahlUi.label(this@buildConverterTab, getString(R.string.convert_value), p, 12.5f, color = p.muted), lp(0, WRAP_CONTENT, 1f))
        addView(
            SahlUi.iconButton(
                this@buildConverterTab,
                if (isPinned) R.drawable.ic_star else R.drawable.ic_star_outline,
                getString(R.string.pin_favorite),
                p,
                tint = if (isPinned) p.gold else p.muted,
            ) {
                haptic(mainCard)
                val nowPinned = FavoriteConversionsStore.toggle(this@buildConverterTab, currentFav)
                Toast.makeText(
                    this@buildConverterTab,
                    getString(if (nowPinned) R.string.pinned_saved else R.string.pinned_removed),
                    Toast.LENGTH_SHORT,
                ).show()
                renderActiveTab()
            }.apply { layoutParams = LinearLayout.LayoutParams(dp(this@buildConverterTab, 36), dp(this@buildConverterTab, 36)) },
        )
    }
    val inputField = SahlUi.textField(this, getString(R.string.convert_value), p).apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        setText(convInputText)
        setSelection(text.length)
    }
    val exprPill = SahlUi.label(this, "", p, 12f, bold = true, color = p.gold).apply {
        visibility = View.GONE
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        textDirection = View.TEXT_DIRECTION_LTR
        setPadding(dp(this@buildConverterTab, 4), dp(this@buildConverterTab, 3), dp(this@buildConverterTab, 4), 0)
    }

    val unitSelectorsRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val fromBtn = unitPickerButton(getString(R.string.convert_from), fromUnit.symbol, UnitConverter.unitName(fromUnit.symbol, ar)) {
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
    val toBtn = unitPickerButton(getString(R.string.convert_to), toUnit.symbol, UnitConverter.unitName(toUnit.symbol, ar)) {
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
            SahlUi.iconButton(this@buildConverterTab, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                haptic(mainCard)
                val text = resultValueView.text?.toString().orEmpty()
                if (text.isNotEmpty() && text != "—") copyText(text)
            },
        )
    }

    mainCard.addView(cardTopRow)
    mainCard.addView(inputField, lp(top = dp(this, 4)))
    mainCard.addView(exprPill)
    mainCard.addView(unitSelectorsRow, lp(top = dp(this, 12)))
    mainCard.addView(View(this).apply { setBackgroundColor(p.ring) }, lp(MATCH_PARENT, dp(this, 1), top = dp(this, 14), bottom = dp(this, 12)))
    mainCard.addView(resultRow)
    col.addView(mainCard)

    // Interactive "All units" reference card
    val allCard = SahlUi.card(this, p, 14)
    allCard.addView(SahlUi.label(this, getString(R.string.all_units), p, 13f, bold = true, color = p.muted))
    val allList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    allCard.addView(allList, lp(top = dp(this, 8)))
    col.addView(allCard, lp(top = dp(this, 12)))

    fun refreshOutputs(raw: String) {
        val parsed = parseExprOrDecimal(raw)
        if (parsed != null && hasMathOperator(raw)) {
            exprPill.text = "= ${NumeralFormatter.format(parsed, numeralStyle, grouping = true)}"
            exprPill.visibility = View.VISIBLE
        } else {
            exprPill.visibility = View.GONE
        }

        if (parsed == null) {
            resultValueView.text = "—"
            allList.removeAllViews()
            return
        }
        val converted = UnitConverter.convert(parsed, fromUnit, toUnit, convCategory)
        resultValueView.text = "${NumeralFormatter.format(converted, numeralStyle)} ${toUnit.symbol}"

        allList.removeAllViews()
        UnitConverter.convertAll(parsed, fromUnit, convCategory).forEachIndexed { idx, (unit, valBd) ->
            val isTarget = unit.symbol == toUnit.symbol
            val formattedVal = NumeralFormatter.format(valBd, numeralStyle)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(this@buildConverterTab, 6), dp(this@buildConverterTab, 8), dp(this@buildConverterTab, 2), dp(this@buildConverterTab, 8))
                background = SahlUi.ripple(
                    if (isTarget) SahlUi.shape(p.accentSoft, dp(this@buildConverterTab, 10)) else null,
                    p.gold,
                    dp(this@buildConverterTab, 10),
                )
                val labelCol = LinearLayout(this@buildConverterTab).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(SahlUi.label(this@buildConverterTab, unit.symbol, p, 14f, bold = isTarget, color = if (isTarget) p.accent else p.ink))
                    addView(SahlUi.label(this@buildConverterTab, UnitConverter.unitName(unit.symbol, ar), p, 11f, color = p.muted))
                }
                addView(labelCol, lp(0, WRAP_CONTENT, 1f))
                addView(
                    TextView(this@buildConverterTab).apply {
                        text = formattedVal
                        textSize = 15f
                        setTextColor(if (isTarget) p.accent else p.ink)
                        if (isTarget) setTypeface(typeface, Typeface.BOLD)
                        gravity = Gravity.END
                        layoutDirection = View.LAYOUT_DIRECTION_LTR
                        textDirection = View.TEXT_DIRECTION_LTR
                    },
                )
                addView(
                    SahlUi.iconButton(this@buildConverterTab, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                        haptic(this)
                        copyText("$formattedVal ${unit.symbol}")
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(dp(this@buildConverterTab, 32), dp(this@buildConverterTab, 32))
                    },
                    lp(dp(this@buildConverterTab, 32), dp(this@buildConverterTab, 32), start = dp(this@buildConverterTab, 4)),
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    haptic(this)
                    convToIndex = idx
                    renderActiveTab()
                }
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

private fun MainActivity.unitPickerButton(caption: String, symbol: String, fullName: String, onClick: () -> Unit): LinearLayout {
    val r = dp(this, 14)
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = SahlUi.ripple(SahlUi.shape(p.surfaceAlt, r, dp(this@unitPickerButton, 1), p.ring), p.gold, r)
        setPadding(dp(this@unitPickerButton, 12), dp(this@unitPickerButton, 8), dp(this@unitPickerButton, 10), dp(this@unitPickerButton, 8))
        addView(SahlUi.label(this@unitPickerButton, caption, p, 11f, color = p.muted))
        val row = LinearLayout(this@unitPickerButton).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(SahlUi.label(this@unitPickerButton, symbol, p, 15.5f, bold = true), lp(0, WRAP_CONTENT, 1f))
            addView(SahlUi.icon(this@unitPickerButton, R.drawable.ic_expand_more, p.muted, 18))
        }
        addView(row, lp(top = dp(this@unitPickerButton, 2)))
        addView(SahlUi.label(this@unitPickerButton, fullName, p, 11f, color = p.muted).apply { maxLines = 1 })
        isClickable = true
        isFocusable = true
        setOnClickListener { haptic(this); onClick() }
    }
}

private fun MainActivity.pickUnit(title: String, selectedIdx: Int, onPick: (Int) -> Unit) {
    val ar = SahlUi.isArabic(this)
    val options = convCategory.units.mapIndexed { idx, u ->
        SahlUi.Option("${u.symbol} — ${UnitConverter.unitName(u.symbol, ar)}", selected = idx == selectedIdx) { onPick(idx) }
    }
    SahlUi.optionsSheet(this, title, options)
}

internal fun MainActivity.categoryLabel(cat: UnitCategory): String = getString(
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
        UnitCategory.TIME -> R.string.cat_time
        UnitCategory.FUEL -> R.string.cat_fuel
        UnitCategory.ANGLE -> R.string.cat_angle
        UnitCategory.FREQUENCY -> R.string.cat_frequency
    },
)
