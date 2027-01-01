package com.sahl.calc

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.sahl.calc.SahlUi.dp
import com.sahl.calc.SahlUi.lp
import java.math.BigDecimal

private const val MAX_UNDO_STACK = 40

private enum class KeyStyle { NUM, OP, SCI, CLEAR, BACKSPACE, EQUALS }

private data class KeySpec(
    val label: String,
    val style: KeyStyle,
    val iconRes: Int = 0,
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit,
)

internal fun MainActivity.buildCalculatorTab(): View {
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(this@buildCalculatorTab, 14), dp(this@buildCalculatorTab, 4), dp(this@buildCalculatorTab, 14), dp(this@buildCalculatorTab, 8))
    }

    val displayCard = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.TOP
        minimumHeight = dp(this@buildCalculatorTab, if (sciOpen) 128 else 156)
        background = SahlUi.shape(p.surface, dp(this@buildCalculatorTab, 22), dp(this@buildCalculatorTab, 1), p.ring)
        setPadding(dp(this@buildCalculatorTab, 16), dp(this@buildCalculatorTab, 10), dp(this@buildCalculatorTab, 12), dp(this@buildCalculatorTab, 10))
    }.also { displayCardView = it }

    // Top pinned mode row
    val modeRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(this@buildCalculatorTab, 36)
    }

    val sciChip = SahlUi.chip(this, getString(R.string.sci_mode), p, selected = sciOpen) {
        haptic(displayCard)
        sciOpen = !sciOpen
        SahlUi.setSciExpanded(this, sciOpen)
        sciContainer?.visibility = if (sciOpen) View.VISIBLE else View.GONE
        sciToggleChip?.let { updateChipStyle(it, sciOpen) }
        angleChip?.visibility = if (sciOpen) View.VISIBLE else View.GONE
        sciSecondChip?.visibility = if (sciOpen) View.VISIBLE else View.GONE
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

    val secondChip = SahlUi.chip(this, getString(R.string.sci_second), p, selected = sciSecond) {
        haptic(displayCard)
        sciSecond = !sciSecond
        sciSecondChip?.let { updateChipStyle(it, sciSecond) }
        renderSciRows()
    }.apply {
        visibility = if (sciOpen) View.VISIBLE else View.GONE
    }.also { sciSecondChip = it }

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

    val undoIcon = SahlUi.iconButton(this, R.drawable.ic_undo, getString(R.string.calc_undo), p, tint = p.muted) {
        if (undoStack.isNotEmpty()) {
            haptic(displayCard)
            val prev = undoStack.removeLast()
            expression = prev
            justEvaluated = false
            updateDisplay(targetCursor = expression.length)
            updateUndoButton()
        }
    }.apply {
        layoutParams = LinearLayout.LayoutParams(dp(this@buildCalculatorTab, 34), dp(this@buildCalculatorTab, 34))
    }.also { undoBtn = it }

    val sendIcon = SahlUi.iconButton(this, R.drawable.ic_send, getString(R.string.calc_send_to), p, tint = p.muted) {
        haptic(displayCard)
        val raw = currentSendValue() ?: return@iconButton
        openSendToSheet(raw)
    }.apply {
        layoutParams = LinearLayout.LayoutParams(dp(this@buildCalculatorTab, 34), dp(this@buildCalculatorTab, 34))
    }

    val copyBtn = SahlUi.iconButton(this, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
        haptic(displayCard)
        val target = currentCopyValue()
        if (target.isNotEmpty()) copyText(target)
    }.apply {
        layoutParams = LinearLayout.LayoutParams(dp(this@buildCalculatorTab, 34), dp(this@buildCalculatorTab, 34))
    }

    val modeScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
    val modeLeft = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(sciChip)
        addView(degChip, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildCalculatorTab, 6)))
        addView(secondChip, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildCalculatorTab, 6)))
        addView(memBadge, lp(WRAP_CONTENT, WRAP_CONTENT, start = dp(this@buildCalculatorTab, 6)))
    }
    modeScroll.addView(modeLeft)

    modeRow.addView(modeScroll, lp(0, WRAP_CONTENT, 1f))
    modeRow.addView(undoIcon, lp(dp(this, 34), dp(this, 34), start = dp(this, 2)))
    modeRow.addView(sendIcon, lp(dp(this, 34), dp(this, 34), start = dp(this, 2)))
    modeRow.addView(copyBtn, lp(dp(this, 34), dp(this, 34), start = dp(this, 2)))
    displayCard.addView(modeRow, lp(MATCH_PARENT, WRAP_CONTENT))

    // Inline mini-tape (up to 2 most recent history items)
    val tape = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.END
    }.also { miniTapeView = it }
    displayCard.addView(tape, lp(MATCH_PARENT, WRAP_CONTENT, top = dp(this, 4)))

    // Spacer pushes expression & preview to bottom
    displayCard.addView(View(this), lp(MATCH_PARENT, 0, 1f))

    // Live grouped cursor-editable expression field
    exprEdit = EditText(this).apply {
        hint = NumeralFormatter.digitLabel(0, numeralStyle)
        setHintTextColor(p.muted)
        setTextColor(p.ink)
        textSize = if (sciOpen) 30f else 36f
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        background = null
        setPadding(dp(this@buildCalculatorTab, 2), 0, dp(this@buildCalculatorTab, 2), 0)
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

    // Preview row + exact fraction chip
    val previewRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL or Gravity.END
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        minimumHeight = dp(this@buildCalculatorTab, 28)
    }

    val fracChip = SahlUi.chip(this, "", p, selected = false) {
        val text = fractionChip?.text?.toString()?.removePrefix("≈ ")?.trim().orEmpty()
        if (text.isNotEmpty()) {
            haptic(displayCard)
            copyText(text)
        }
    }.apply {
        visibility = View.GONE
        setTextColor(p.gold)
        textSize = 12f
        minHeight = dp(this@buildCalculatorTab, 24)
        setPadding(dp(this@buildCalculatorTab, 9), dp(this@buildCalculatorTab, 2), dp(this@buildCalculatorTab, 9), dp(this@buildCalculatorTab, 2))
        background = SahlUi.ripple(
            SahlUi.shape(p.surfaceAlt, dp(this@buildCalculatorTab, 12), dp(this@buildCalculatorTab, 1), p.gold),
            p.gold,
            dp(this@buildCalculatorTab, 12),
        )
    }.also { fractionChip = it }

    previewView = TextView(this).apply {
        textSize = 19f
        setTextColor(p.muted)
        includeFontPadding = false
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        maxLines = 1
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        textDirection = View.TEXT_DIRECTION_LTR
        isClickable = true
        isFocusable = true
        setOnClickListener {
            if (previewView?.text?.isNotEmpty() == true && !justEvaluated) {
                haptic(this)
                commitEvaluation()
            }
        }
    }

    previewRow.addView(fracChip, lp(WRAP_CONTENT, WRAP_CONTENT, end = dp(this, 8)))
    previewRow.addView(previewView, lp(0, WRAP_CONTENT, 1f))
    displayCard.addView(previewRow, lp(MATCH_PARENT, WRAP_CONTENT, top = dp(this, 2)))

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
        KeySpec(getString(R.string.calc_ans), KeyStyle.SCI) { insertAns() },
        KeySpec("±", KeyStyle.SCI) { toggleSign() },
    )
    val memRowView = buildKeyRow(memRowKeys, 34)
    memRecallKey = memRowView.getChildAt(1) as? TextView
    sciPad.addView(memRowView)

    val rowsHost = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }.also { sciRowsContainer = it }
    sciPad.addView(rowsHost, lp(top = dp(this, 4)))
    renderSciRows()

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
            KeySpec("()", KeyStyle.OP) { insertSmartParen() },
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
            KeySpec(
                "⌫",
                KeyStyle.BACKSPACE,
                iconRes = R.drawable.ic_backspace,
                onLongClick = { clearAll() },
            ) { backspaceAtCursor() },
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
    updateUndoButton()
    refreshMiniTape()
    updateDisplay(targetCursor = expression.length)
    return col
}

private fun MainActivity.renderSciRows() {
    val host = sciRowsContainer ?: return
    host.removeAllViews()
    val sciRow1 = if (!sciSecond) {
        listOf("sin" to "sin(", "cos" to "cos(", "tan" to "tan(", "log" to "log(", "ln" to "ln(")
    } else {
        listOf("sin⁻¹" to "sin⁻¹(", "cos⁻¹" to "cos⁻¹(", "tan⁻¹" to "tan⁻¹(", "log₂" to "log2(", "eˣ" to "exp(")
    }
    val sciRow2 = if (!sciSecond) {
        listOf("(" to "(", ")" to ")", "√" to "√(", "xʸ" to "^", "π" to "π", "e" to "e")
    } else {
        listOf("∛" to "∛(", "x²" to "^2", "n!" to "!", "|x|" to "abs(", "1/x" to "1÷(", "mod" to " mod ")
    }
    host.addView(buildKeyRow(sciRow1.map { (lbl, ins) -> KeySpec(lbl, KeyStyle.SCI) { insertAtCursor(ins) } }, 36))
    host.addView(buildKeyRow(sciRow2.map { (lbl, ins) -> KeySpec(lbl, KeyStyle.SCI) { insertAtCursor(ins) } }, 36), lp(top = dp(this, 4)))
}

private fun MainActivity.refreshMiniTape() {
    val tape = miniTapeView ?: return
    tape.removeAllViews()
    val recent = HistoryStore.load(this).take(2).reversed()
    if (recent.isEmpty()) {
        tape.visibility = View.GONE
        return
    }
    tape.visibility = View.VISIBLE
    recent.forEach { entry ->
        val exprTxt = NumeralFormatter.formatExpressionGrouped(entry.expression, numeralStyle)
        val resTxt = NumeralFormatter.localizeDigits(entry.result, numeralStyle)
        val line = TextView(this).apply {
            text = "$exprTxt = $resTxt"
            textSize = 12f
            setTextColor(p.muted)
            alpha = 0.78f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.START
            gravity = Gravity.END
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(this@refreshMiniTape, 4), dp(this@refreshMiniTape, 1), dp(this@refreshMiniTape, 2), dp(this@refreshMiniTape, 1))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(this)
                val clean = entry.result.replace(",", "").replace('−', '-')
                insertAtCursor(clean)
            }
        }
        tape.addView(line, lp(MATCH_PARENT, WRAP_CONTENT))
    }
}

private fun MainActivity.applyCalculatorDensity() {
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
        dc.minimumHeight = dp(this, if (sciOpen) 128 else 156)
        (dc.layoutParams as? LinearLayout.LayoutParams)?.apply {
            bottomMargin = dp(this@applyCalculatorDensity, if (sciOpen) 6 else 10)
            dc.layoutParams = this
        }
    }
}

private fun MainActivity.buildKeyRow(keys: List<KeySpec>, heightDp: Int): LinearLayout {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        isBaselineAligned = false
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
                background = SahlUi.ripple(SahlUi.shape(bg, r, dp(this@buildKeyRow, 1), strokeColor), p.gold, r)
                isClickable = true
                isFocusable = true
                setOnClickListener { haptic(this); k.onClick() }
                k.onLongClick?.let { lc ->
                    setOnLongClickListener {
                        haptic(this)
                        lc()
                        true
                    }
                }
            }
        } else {
            TextView(this).apply {
                text = k.label
                textSize = when (k.style) {
                    KeyStyle.SCI -> if (k.label.length >= 4) 11.5f else 13f
                    KeyStyle.OP, KeyStyle.EQUALS -> 22f
                    KeyStyle.CLEAR -> 16f
                    else -> 22f
                }
                setTextColor(fg)
                maxLines = 1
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
                    SahlUi.shape(bg, r, if (k.style == KeyStyle.EQUALS) 0 else dp(this@buildKeyRow, 1), strokeColor),
                    if (k.style == KeyStyle.EQUALS) Color.WHITE else p.gold,
                    r,
                )
                isClickable = true
                isFocusable = true
                setOnClickListener { haptic(this); k.onClick() }
                k.onLongClick?.let { lc ->
                    setOnLongClickListener {
                        haptic(this)
                        lc()
                        true
                    }
                }
            }
        }
        row.addView(keyView, lp(0, dp(this, heightDp), 1f, start = if (i > 0) dp(this, 6) else 0))
    }
    return row
}

private fun MainActivity.pushUndo() {
    if (undoStack.lastOrNull() == expression) return
    undoStack.addLast(expression)
    while (undoStack.size > MAX_UNDO_STACK) undoStack.removeFirst()
    updateUndoButton()
}

private fun MainActivity.updateUndoButton() {
    val enabled = undoStack.isNotEmpty()
    undoBtn?.let { btn ->
        btn.isEnabled = enabled
        btn.alpha = if (enabled) 1f else 0.35f
        btn.imageTintList = ColorStateList.valueOf(if (enabled) p.ink else p.muted)
    }
}

private fun MainActivity.currentRawSelection(): Pair<Int, Int> {
    val et = exprEdit ?: return expression.length to expression.length
    val formatted = et.text?.toString().orEmpty()
    val sF = et.selectionStart.takeIf { it >= 0 } ?: formatted.length
    val eF = et.selectionEnd.takeIf { it >= 0 } ?: sF
    val sRaw = NumeralFormatter.formattedToRawCursor(formatted, minOf(sF, eF)).coerceIn(0, expression.length)
    val eRaw = NumeralFormatter.formattedToRawCursor(formatted, maxOf(sF, eF)).coerceIn(0, expression.length)
    return sRaw to eRaw
}

private fun MainActivity.insertDigit(d: String) {
    pushUndo()
    if (justEvaluated) {
        expression = d
        justEvaluated = false
        updateDisplay(targetRawCursor = expression.length)
        return
    }
    val (s, e) = currentRawSelection()
    expression = expression.replaceRange(s, e, d)
    updateDisplay(targetRawCursor = s + d.length)
}

private fun MainActivity.insertDot() {
    pushUndo()
    if (justEvaluated) {
        expression = "0."
        justEvaluated = false
        updateDisplay(targetRawCursor = expression.length)
        return
    }
    val (s, e) = currentRawSelection()
    val before = expression.substring(0, s)
    val tail = before.takeLastWhile { it.isDigit() || it == '.' }
    val afterHead = expression.substring(e).takeWhile { it.isDigit() || it == '.' }
    if (tail.contains('.') || afterHead.contains('.')) return
    val ins = if (tail.isEmpty()) "0." else "."
    expression = expression.replaceRange(s, e, ins)
    updateDisplay(targetRawCursor = s + ins.length)
}

private fun MainActivity.insertOperator(op: String) {
    pushUndo()
    justEvaluated = false
    val (s, e) = currentRawSelection()
    if (expression.isEmpty()) {
        if (op == "−") {
            expression = op
            updateDisplay(targetRawCursor = 1)
        }
        return
    }
    if (s == e && s > 0 && expression[s - 1] in charArrayOf('+', '−', '×', '÷', '^')) {
        expression = expression.replaceRange(s - 1, s, op)
        updateDisplay(targetRawCursor = s)
    } else {
        expression = expression.replaceRange(s, e, op)
        updateDisplay(targetRawCursor = s + op.length)
    }
}

private fun MainActivity.insertSmartParen() {
    val (s, _) = currentRawSelection()
    val token = ExpressionEvaluator.smartParenToken(expression, s)
    insertAtCursor(token)
}

private fun MainActivity.insertAns() {
    if (lastAnswer == null && !expression.contains("Ans", ignoreCase = true)) {
        // Still allow inserting Ans (evaluates to 0 if unset)
    }
    insertAtCursor("Ans")
}

private fun MainActivity.toggleSign() {
    if (expression.isEmpty()) {
        pushUndo()
        expression = "−"
        updateDisplay(targetRawCursor = 1)
        return
    }
    pushUndo()
    justEvaluated = false
    val trimmed = expression.trim()
    val isSingleNumber = trimmed.matches(Regex("^[-−]?\\d+(\\.\\d+)?$"))
    if (isSingleNumber) {
        expression = if (trimmed.startsWith("−") || trimmed.startsWith("-")) {
            trimmed.substring(1)
        } else {
            "−$trimmed"
        }
    } else if (trimmed.startsWith("−(") && trimmed.endsWith(")")) {
        expression = trimmed.substring(2, trimmed.length - 1)
    } else {
        expression = "−($trimmed)"
    }
    updateDisplay(targetRawCursor = expression.length)
}

internal fun MainActivity.insertAtCursor(token: String) {
    pushUndo()
    if (justEvaluated && (token == "π" || token == "e" || token == "Ans" || token.endsWith("("))) {
        expression = token
        justEvaluated = false
        updateDisplay(targetRawCursor = expression.length)
        return
    }
    justEvaluated = false
    val (s, e) = currentRawSelection()
    expression = expression.replaceRange(s, e, token)
    updateDisplay(targetRawCursor = s + token.length)
}

private fun MainActivity.backspaceAtCursor() {
    justEvaluated = false
    if (expression.isEmpty()) return
    pushUndo()
    val (s, e) = currentRawSelection()
    if (s != e) {
        expression = expression.removeRange(s, e)
        updateDisplay(targetRawCursor = s)
        return
    }
    if (s == 0) return
    val before = expression.substring(0, s)
    val funcSuffixes = listOf(
        "sin⁻¹(", "cos⁻¹(", "tan⁻¹(",
        " mod ", "log2(", "exp(", "abs(",
        "sin(", "cos(", "tan(", "log(", "ln(",
        "Ans", "√(", "∛(",
    )
    val match = funcSuffixes.firstOrNull { before.endsWith(it) }
    val dropLen = match?.length ?: 1
    expression = expression.removeRange(s - dropLen, s)
    updateDisplay(targetRawCursor = s - dropLen)
}

private fun MainActivity.clearAll() {
    if (expression.isNotEmpty()) pushUndo()
    expression = ""
    justEvaluated = false
    updateDisplay(targetRawCursor = 0)
}

private fun MainActivity.memoryClear() {
    memory.clear()
    MemoryStore.save(this, memory)
    updateMemoryBadge()
    Toast.makeText(this, getString(R.string.mem_cleared), Toast.LENGTH_SHORT).show()
}

private fun MainActivity.memoryRecall() {
    val v = memory.recall()
    if (v == null) {
        Toast.makeText(this, getString(R.string.mem_empty), Toast.LENGTH_SHORT).show()
        return
    }
    val raw = NumeralFormatter.format(v, NumeralStyle.WESTERN, grouping = false).replace('−', '-')
    if (justEvaluated) {
        pushUndo()
        expression = raw
        justEvaluated = false
        updateDisplay(targetRawCursor = expression.length)
    } else {
        insertAtCursor(raw)
    }
}

private fun MainActivity.memoryAdd(negate: Boolean) {
    val currentVal = when {
        expression.isBlank() -> return
        else -> when (val res = ExpressionEvaluator.evaluate(expression, angleUnit, ans = lastAnswer, autoCloseParens = true)) {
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

private fun MainActivity.updateMemoryBadge() {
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

private fun MainActivity.commitEvaluation() {
    if (expression.isBlank()) return
    when (val res = ExpressionEvaluator.evaluate(expression, angleUnit, ans = lastAnswer, autoCloseParens = true)) {
        is EvalResult.Ok -> {
            lastAnswer = res.value
            val rawFormatted = NumeralFormatter.format(res.value, NumeralStyle.WESTERN, grouping = false)
            val displayFormatted = NumeralFormatter.format(res.value, numeralStyle, grouping = true)
            HistoryStore.add(this, HistoryEntry(expression, rawFormatted))
            pushUndo()
            expression = rawFormatted.replace('−', '-')
            justEvaluated = true
            exprEdit?.setText(displayFormatted)
            exprEdit?.setTextColor(p.ink)
            exprEdit?.textSize = fitExprSize(displayFormatted.length)
            exprEdit?.setSelection(displayFormatted.length)
            previewView?.text = ""
            updateFractionChip(res.value)
            refreshMiniTape()
        }
        is EvalResult.Error -> {
            previewView?.setTextColor(p.red)
            previewView?.text = errorMessage(res.kind)
            fractionChip?.visibility = View.GONE
        }
    }
}

internal fun MainActivity.updateDisplay(
    targetCursor: Int? = null,
    targetRawCursor: Int? = null,
    keepCursor: Boolean = false,
) {
    val shownExpr = NumeralFormatter.formatExpressionGrouped(expression, numeralStyle)
    val desiredRaw = when {
        targetRawCursor != null -> targetRawCursor
        keepCursor -> currentRawSelection().first
        targetCursor != null -> targetCursor
        else -> expression.length
    }.coerceIn(0, expression.length)
    val formattedCursor = NumeralFormatter.rawToFormattedCursor(expression, desiredRaw)

    exprEdit?.let { et ->
        if (et.text?.toString() != shownExpr) {
            et.setText(shownExpr)
        }
        et.hint = NumeralFormatter.digitLabel(0, numeralStyle)
        et.setTextColor(p.ink)
        et.textSize = fitExprSize(shownExpr.length.coerceAtLeast(1))
        val safePos = formattedCursor.coerceIn(0, shownExpr.length)
        runCatching { et.setSelection(safePos) }
    }

    previewView?.setTextColor(p.muted)
    if (expression.isEmpty()) {
        previewView?.text = ""
        fractionChip?.visibility = View.GONE
    } else if (justEvaluated) {
        previewView?.text = ""
        val evaluated = parseDecimal(expression)
        updateFractionChip(evaluated)
    } else {
        val res = ExpressionEvaluator.evaluate(expression, angleUnit, ans = lastAnswer, autoCloseParens = true)
        if (res is EvalResult.Ok) {
            previewView?.text = "= " + NumeralFormatter.format(res.value, numeralStyle, grouping = true)
            updateFractionChip(res.value)
        } else {
            previewView?.text = ""
            fractionChip?.visibility = View.GONE
        }
    }
}

private fun MainActivity.updateFractionChip(value: BigDecimal?) {
    val chip = fractionChip ?: return
    val frac = value?.let { NumeralFormatter.toFractionString(it, numeralStyle) }
    if (frac != null) {
        chip.text = getString(R.string.calc_fraction_fmt, frac)
        chip.visibility = View.VISIBLE
    } else {
        chip.visibility = View.GONE
    }
}

private fun MainActivity.fitExprSize(len: Int): Float = if (sciOpen) {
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

private fun MainActivity.currentCopyValue(): String {
    val preview = previewView?.text?.toString()?.removePrefix("= ")?.trim().orEmpty()
    if (preview.isNotEmpty() && !preview.startsWith(getString(R.string.err_div_zero))) return preview
    return exprEdit?.text?.toString().orEmpty()
}

private fun MainActivity.currentSendValue(): String? {
    if (expression.isBlank()) return null
    val res = ExpressionEvaluator.evaluate(expression, angleUnit, ans = lastAnswer, autoCloseParens = true)
    return if (res is EvalResult.Ok) {
        NumeralFormatter.format(res.value, NumeralStyle.WESTERN, grouping = false).replace('−', '-')
    } else {
        parseDecimal(expression)?.toPlainString()
    }
}

private fun MainActivity.openSendToSheet(valueStr: String) {
    SahlUi.optionsSheet(
        this,
        getString(R.string.calc_send_to),
        listOf(
            SahlUi.Option(getString(R.string.calc_send_currency), R.drawable.ic_currency) { sendToCurrency(valueStr) },
            SahlUi.Option(getString(R.string.calc_send_units), R.drawable.ic_convert) { sendToConverter(valueStr) },
            SahlUi.Option(getString(R.string.calc_send_discount), R.drawable.ic_percent) { sendToDiscount(valueStr) },
            SahlUi.Option(getString(R.string.calc_send_loan), R.drawable.ic_tools) { sendToLoan(valueStr) },
        ),
    )
}

private fun MainActivity.errorMessage(kind: CalcError): String = when (kind) {
    CalcError.DIVIDE_BY_ZERO -> getString(R.string.err_div_zero)
    CalcError.INVALID_DOMAIN -> getString(R.string.err_domain)
    CalcError.SYNTAX_ERROR -> getString(R.string.err_syntax)
    CalcError.OVERFLOW -> getString(R.string.err_overflow)
}
