package com.sahl.calc

import android.app.Dialog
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
import java.math.BigDecimal

internal fun MainActivity.buildCurrencyTab(): View {
    val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(this@buildCurrencyTab, 14), dp(this@buildCurrencyTab, 8), dp(this@buildCurrencyTab, 14), dp(this@buildCurrencyTab, 20))
    }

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
    val amountField = SahlUi.textField(this, getString(R.string.currency_amount), p).apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        setText(currAmountText)
        setSelection(text.length)
    }
    val exprPill = SahlUi.label(this, "", p, 12f, bold = true, color = p.gold).apply {
        visibility = View.GONE
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        textDirection = View.TEXT_DIRECTION_LTR
        setPadding(dp(this@buildCurrencyTab, 4), dp(this@buildCurrencyTab, 3), dp(this@buildCurrencyTab, 4), 0)
    }
    mainCard.addView(SahlUi.label(this, getString(R.string.currency_amount), p, 12.5f, color = p.muted))
    mainCard.addView(amountField, lp(top = dp(this, 6)))
    mainCard.addView(exprPill)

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
        val left = LinearLayout(this@buildCurrencyTab).apply {
            orientation = LinearLayout.VERTICAL
            addView(resultValueView)
            addView(unitRateView, lp(top = dp(this@buildCurrencyTab, 2)))
        }
        addView(left, lp(0, WRAP_CONTENT, 1f))
        addView(
            SahlUi.iconButton(this@buildCurrencyTab, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                haptic(mainCard)
                val t = resultValueView.text?.toString().orEmpty()
                if (t.isNotEmpty() && t != "—") copyText(t)
            },
        )
    }
    mainCard.addView(resultRow)

    // Custom Rate Override chip row
    val customRate = CurrencyCacheStore.getCustomRate(this, currFrom, currTo)
    val customRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val customChip = SahlUi.chip(
        this,
        if (customRate != null) {
            getString(
                R.string.currency_custom_active_fmt,
                currFrom,
                NumeralFormatter.format(customRate, numeralStyle, grouping = true, maxFractionDigits = 4),
                currTo,
            )
        } else {
            getString(R.string.currency_custom_rate)
        },
        p,
        selected = customRate != null,
    ) {
        haptic(customRow)
        openCustomRateSheet()
    }.apply {
        if (customRate != null) {
            setTextColor(p.gold)
            background = SahlUi.ripple(
                SahlUi.shape(p.surfaceAlt, dp(this@buildCurrencyTab, 16), dp(this@buildCurrencyTab, 1), p.gold),
                p.gold,
                dp(this@buildCurrencyTab, 16),
            )
        }
    }
    customRow.addView(customChip)
    if (customRate != null) {
        customRow.addView(
            SahlUi.iconButton(this, R.drawable.ic_close, getString(R.string.currency_use_live), p, tint = p.muted) {
                haptic(customRow)
                CurrencyCacheStore.clearCustomRate(this, currFrom, currTo)
                renderActiveTab()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(dp(this@buildCurrencyTab, 32), dp(this@buildCurrencyTab, 32))
            },
            lp(dp(this, 32), dp(this, 32), start = dp(this, 4)),
        )
    }
    mainCard.addView(customRow, lp(top = dp(this, 10)))

    col.addView(mainCard)

    // Custom Pinned Multi-Currency Board
    val pinnedCodes = CurrencyCacheStore.loadPinned(this)
    val boardCard = SahlUi.card(this, p, 14)
    val boardHeader = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(SahlUi.label(this@buildCurrencyTab, getString(R.string.currency_pinned_board), p, 13f, bold = true, color = p.muted), lp(0, WRAP_CONTENT, 1f))
        val targetPinned = CurrencyCacheStore.isPinned(this@buildCurrencyTab, currTo)
        addView(
            SahlUi.chip(
                this@buildCurrencyTab,
                if (targetPinned) "${getString(R.string.currency_unpin)} $currTo" else "${getString(R.string.currency_pin)} $currTo",
                p,
                selected = targetPinned,
            ) {
                haptic(boardCard)
                val nowPinned = CurrencyCacheStore.togglePinned(this@buildCurrencyTab, currTo)
                Toast.makeText(
                    this@buildCurrencyTab,
                    getString(if (nowPinned) R.string.currency_pinned_msg else R.string.currency_unpinned_msg),
                    Toast.LENGTH_SHORT,
                ).show()
                renderActiveTab()
            },
        )
    }
    boardCard.addView(boardHeader)
    val boardList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    boardCard.addView(boardList, lp(top = dp(this, 8)))
    col.addView(boardCard, lp(top = dp(this, 12)))

    val ar = SahlUi.isArabic(this)
    fun refreshOutputs(raw: String) {
        val amount = parseExprOrDecimal(raw)
        if (amount != null && hasMathOperator(raw)) {
            exprPill.text = "= ${NumeralFormatter.format(amount, numeralStyle, grouping = true)}"
            exprPill.visibility = View.VISIBLE
        } else {
            exprPill.visibility = View.GONE
        }

        val activeCustom = CurrencyCacheStore.getCustomRate(this, currFrom, currTo)
        val oneUnit = CurrencyEngine.convertWithOverride(BigDecimal.ONE, currFrom, currTo, currencySnapshot.rates, activeCustom)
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
        val converted = CurrencyEngine.convertWithOverride(amount, currFrom, currTo, currencySnapshot.rates, activeCustom)
        resultValueView.text = if (converted != null) {
            "${NumeralFormatter.formatMoney(converted, numeralStyle)} $currTo"
        } else "—"

        boardList.removeAllViews()
        pinnedCodes.forEachIndexed { idx, code ->
            val rowOverride = CurrencyCacheStore.getCustomRate(this, currFrom, code)
            val v = CurrencyEngine.convertWithOverride(amount, currFrom, code, currencySnapshot.rates, rowOverride) ?: return@forEachIndexed
            val isTarget = code == currTo
            val sym = CurrencyEngine.currencySymbol(code)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(this@buildCurrencyTab, 6), dp(this@buildCurrencyTab, 8), dp(this@buildCurrencyTab, 2), dp(this@buildCurrencyTab, 8))
                background = SahlUi.ripple(
                    if (isTarget) SahlUi.shape(p.accentSoft, dp(this@buildCurrencyTab, 10)) else null,
                    p.gold,
                    dp(this@buildCurrencyTab, 10),
                )
                // Symbol badge
                val badge = TextView(this@buildCurrencyTab).apply {
                    text = sym
                    textSize = 11.5f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(if (isTarget) p.accent else p.gold)
                    gravity = Gravity.CENTER
                    minWidth = dp(this@buildCurrencyTab, 36)
                    setPadding(dp(this@buildCurrencyTab, 6), dp(this@buildCurrencyTab, 4), dp(this@buildCurrencyTab, 6), dp(this@buildCurrencyTab, 4))
                    background = SahlUi.shape(p.surfaceAlt, dp(this@buildCurrencyTab, 8), dp(this@buildCurrencyTab, 1), if (isTarget) p.accent else p.ring)
                }
                addView(badge, lp(WRAP_CONTENT, WRAP_CONTENT, end = dp(this@buildCurrencyTab, 10)))

                val nameCol = LinearLayout(this@buildCurrencyTab).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(SahlUi.label(this@buildCurrencyTab, code, p, 14.5f, bold = true, color = if (isTarget) p.accent else p.ink))
                    addView(SahlUi.label(this@buildCurrencyTab, CurrencyEngine.currencyName(code, ar), p, 11.5f, color = p.muted))
                }
                addView(nameCol, lp(0, WRAP_CONTENT, 1f))
                val formattedVal = NumeralFormatter.formatMoney(v, numeralStyle)
                addView(
                    TextView(this@buildCurrencyTab).apply {
                        text = formattedVal
                        textSize = 15.5f
                        setTextColor(if (isTarget) p.accent else p.ink)
                        setTypeface(typeface, if (isTarget) Typeface.BOLD else Typeface.NORMAL)
                        layoutDirection = View.LAYOUT_DIRECTION_LTR
                        textDirection = View.TEXT_DIRECTION_LTR
                    },
                )
                addView(
                    SahlUi.iconButton(this@buildCurrencyTab, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                        haptic(this)
                        copyText("$formattedVal $code")
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(dp(this@buildCurrencyTab, 32), dp(this@buildCurrencyTab, 32))
                    },
                    lp(dp(this@buildCurrencyTab, 32), dp(this@buildCurrencyTab, 32), start = dp(this@buildCurrencyTab, 4)),
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    haptic(this)
                    currTo = code
                    CurrencyCacheStore.savePair(this@buildCurrencyTab, currFrom, currTo)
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

private fun MainActivity.openCustomRateSheet() {
    val existing = CurrencyCacheStore.getCustomRate(this, currFrom, currTo)
    val liveRate = CurrencyEngine.convert(BigDecimal.ONE, currFrom, currTo, currencySnapshot.rates)
    val field = SahlUi.numberField(this, getString(R.string.currency_custom_hint_fmt, currFrom, currTo), p).apply {
        setText(
            when {
                existing != null -> existing.stripTrailingZeros().toPlainString()
                liveRate != null -> NumeralFormatter.format(liveRate, NumeralStyle.WESTERN, grouping = false, maxFractionDigits = 4)
                else -> ""
            },
        )
        setSelection(text.length)
    }
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(SahlUi.label(this@openCustomRateSheet, getString(R.string.currency_custom_hint_fmt, currFrom, currTo), p, 13f, color = p.muted))
        addView(field, lp(top = dp(this@openCustomRateSheet, 10)))
    }
    SahlUi.bottomSheet(
        this,
        getString(R.string.currency_custom_title),
        content,
        actions = listOf(
            SahlUi.Action(getString(R.string.currency_use_live)) {
                CurrencyCacheStore.clearCustomRate(this, currFrom, currTo)
                renderActiveTab()
            },
            SahlUi.Action(getString(R.string.currency_save_rate), primary = true) {
                val parsed = parseDecimal(field.text?.toString().orEmpty())
                if (parsed != null && parsed > BigDecimal.ZERO) {
                    CurrencyCacheStore.setCustomRate(this, currFrom, currTo, parsed)
                } else {
                    CurrencyCacheStore.clearCustomRate(this, currFrom, currTo)
                }
                renderActiveTab()
            },
        ),
    )
}

private fun MainActivity.currencyPickerButton(caption: String, code: String, onClick: () -> Unit): LinearLayout {
    val r = dp(this, 14)
    val ar = SahlUi.isArabic(this)
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = SahlUi.ripple(SahlUi.shape(p.surfaceAlt, r, dp(this@currencyPickerButton, 1), p.ring), p.gold, r)
        setPadding(dp(this@currencyPickerButton, 12), dp(this@currencyPickerButton, 8), dp(this@currencyPickerButton, 10), dp(this@currencyPickerButton, 8))
        addView(SahlUi.label(this@currencyPickerButton, caption, p, 11f, color = p.muted))
        val row = LinearLayout(this@currencyPickerButton).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(SahlUi.label(this@currencyPickerButton, code, p, 16f, bold = true), lp(0, WRAP_CONTENT, 1f))
            addView(SahlUi.icon(this@currencyPickerButton, R.drawable.ic_expand_more, p.muted, 18))
        }
        addView(row, lp(top = dp(this@currencyPickerButton, 2)))
        addView(SahlUi.label(this@currencyPickerButton, CurrencyEngine.currencyName(code, ar), p, 11f, color = p.muted).apply {
            maxLines = 1
        })
        isClickable = true
        isFocusable = true
        setOnClickListener { haptic(this); onClick() }
    }
}

private fun MainActivity.openCurrencyPickerSheet(title: String, selectedCode: String, onPick: (String) -> Unit) {
    val ar = SahlUi.isArabic(this)
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val searchField = SahlUi.textField(this, getString(R.string.currency_search_hint), p)
    val searchRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(
            SahlUi.icon(this@openCurrencyPickerSheet, R.drawable.ic_search, p.muted, 20),
            lp(dp(this@openCurrencyPickerSheet, 20), dp(this@openCurrencyPickerSheet, 20), end = dp(this@openCurrencyPickerSheet, 8)),
        )
        addView(searchField, lp(0, WRAP_CONTENT, 1f))
    }
    col.addView(searchRow, lp(bottom = dp(this, 10)))

    val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    col.addView(listContainer)
    lateinit var dialog: Dialog

    fun populate(query: String) {
        listContainer.removeAllViews()
        val pinned = CurrencyCacheStore.loadPinned(this)
        val codes = CurrencyEngine.filterCurrencies(currencySnapshot.rates.keys, query, ar, pinned)
        codes.forEach { code ->
            val name = CurrencyEngine.currencyName(code, ar)
            val isPinned = code in pinned
            val labelText = if (name == code) code else "$code — $name"
            val row = SahlUi.sheetRow(this, p, labelText, 0, selected = code == selectedCode) {
                dialog.dismiss()
                onPick(code)
            }
            row.addView(
                SahlUi.iconButton(
                    this,
                    if (isPinned) R.drawable.ic_star else R.drawable.ic_star_outline,
                    getString(if (isPinned) R.string.currency_unpin else R.string.currency_pin),
                    p,
                    tint = if (isPinned) p.gold else p.muted,
                ) {
                    haptic(row)
                    val nowPinned = CurrencyCacheStore.togglePinned(this, code)
                    Toast.makeText(
                        this,
                        getString(if (nowPinned) R.string.currency_pinned_msg else R.string.currency_unpinned_msg),
                        Toast.LENGTH_SHORT,
                    ).show()
                    populate(query)
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(dp(this@openCurrencyPickerSheet, 34), dp(this@openCurrencyPickerSheet, 34))
                },
                lp(dp(this, 34), dp(this, 34), start = dp(this, 4)),
            )
            listContainer.addView(row)
        }
    }

    populate("")
    watch(searchField) { populate(it) }
    dialog = SahlUi.bottomSheet(this, "$title · ${getString(R.string.currency_search)}", col)
}

private fun MainActivity.refreshCurrencyRates(silent: Boolean) {
    if (currRefreshing) return
    currRefreshing = true
    if (activeTab == MainActivity.Tab.CURRENCY) renderActiveTab()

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
            if (activeTab == MainActivity.Tab.CURRENCY) renderActiveTab()
        }
    }
}

private fun MainActivity.formatAge(cachedAtMs: Long): String {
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
