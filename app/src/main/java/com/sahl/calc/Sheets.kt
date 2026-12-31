package com.sahl.calc

import android.app.Dialog
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView
import com.sahl.calc.SahlUi.dp
import com.sahl.calc.SahlUi.lp

// ------------------------------------------------------------------ HISTORY SHEET

internal fun MainActivity.openHistorySheet() {
    val allEntries = HistoryStore.load(this)
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    lateinit var dialog: Dialog

    val clearBtn = if (allEntries.isNotEmpty()) {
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
                if (activeTab == MainActivity.Tab.CALC) renderActiveTab()
                openHistorySheet()
            }
        }
    } else null

    if (allEntries.isEmpty()) {
        col.addView(
            SahlUi.label(this, getString(R.string.history_empty), p, 15f, color = p.muted).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(0, dp(this@openHistorySheet, 28), 0, dp(this@openHistorySheet, 28))
            },
        )
        dialog = SahlUi.bottomSheet(this, getString(R.string.history), col, headerAction = clearBtn)
        return
    }

    val searchField = SahlUi.textField(this, getString(R.string.history_search_hint), p)
    val searchRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(
            SahlUi.icon(this@openHistorySheet, R.drawable.ic_search, p.muted, 20),
            lp(dp(this@openHistorySheet, 20), dp(this@openHistorySheet, 20), end = dp(this@openHistorySheet, 8)),
        )
        addView(searchField, lp(0, WRAP_CONTENT, 1f))
    }
    col.addView(searchRow, lp(bottom = dp(this, 6)))
    col.addView(
        SahlUi.label(this, getString(R.string.history_hint), p, 12f, color = p.muted).apply {
            setPadding(dp(this@openHistorySheet, 4), 0, dp(this@openHistorySheet, 4), dp(this@openHistorySheet, 8))
        },
    )

    val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    col.addView(listContainer)

    fun renderList(query: String) {
        val currentAll = HistoryStore.load(this)
        val indexed = currentAll.mapIndexed { origIdx, entry -> origIdx to entry }
        val filteredEntries = HistoryStore.filterEntries(currentAll, query)
        listContainer.removeAllViews()
        if (filteredEntries.isEmpty()) {
            listContainer.addView(
                SahlUi.label(this, getString(R.string.history_no_matches), p, 14f, color = p.muted).apply {
                    gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    setPadding(0, dp(this@openHistorySheet, 20), 0, dp(this@openHistorySheet, 20))
                },
            )
            return
        }

        val usedIndices = mutableSetOf<Int>()
        filteredEntries.forEachIndexed { displayIdx, entry ->
            val origIdx = indexed.firstOrNull { (i, e) -> i !in usedIndices && e == entry }?.first ?: -1
            if (origIdx >= 0) usedIndices.add(origIdx)

            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(this@openHistorySheet, 12), dp(this@openHistorySheet, 10), dp(this@openHistorySheet, 8), dp(this@openHistorySheet, 8))
                background = SahlUi.ripple(
                    SahlUi.shape(
                        p.surfaceAlt,
                        dp(this@openHistorySheet, 14),
                        dp(this@openHistorySheet, 1),
                        if (entry.pinned) p.gold else p.ring,
                    ),
                    p.gold,
                    dp(this@openHistorySheet, 14),
                )

                val topRow = LinearLayout(this@openHistorySheet).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val textCol = LinearLayout(this@openHistorySheet).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(
                            TextView(this@openHistorySheet).apply {
                                text = NumeralFormatter.formatExpressionGrouped(entry.expression, numeralStyle)
                                textSize = 13.5f
                                setTextColor(p.muted)
                                layoutDirection = View.LAYOUT_DIRECTION_LTR
                                textDirection = View.TEXT_DIRECTION_LTR
                            },
                        )
                        addView(
                            TextView(this@openHistorySheet).apply {
                                text = "= " + NumeralFormatter.localizeDigits(entry.result, numeralStyle)
                                textSize = 19f
                                setTextColor(p.accent)
                                setTypeface(typeface, Typeface.BOLD)
                                layoutDirection = View.LAYOUT_DIRECTION_LTR
                                textDirection = View.TEXT_DIRECTION_LTR
                            },
                            lp(top = dp(this@openHistorySheet, 1)),
                        )
                    }
                    addView(textCol, lp(0, WRAP_CONTENT, 1f))
                    if (origIdx >= 0) {
                        addView(
                            SahlUi.iconButton(
                                this@openHistorySheet,
                                if (entry.pinned) R.drawable.ic_star else R.drawable.ic_star_outline,
                                getString(if (entry.pinned) R.string.history_unpin else R.string.history_pin),
                                p,
                                tint = if (entry.pinned) p.gold else p.muted,
                            ) {
                                haptic(this)
                                HistoryStore.togglePin(this@openHistorySheet, origIdx)
                                renderList(searchField.text?.toString().orEmpty())
                            }.apply {
                                layoutParams = LinearLayout.LayoutParams(dp(this@openHistorySheet, 32), dp(this@openHistorySheet, 32))
                            },
                        )
                    }
                    addView(
                        SahlUi.iconButton(this@openHistorySheet, R.drawable.ic_copy, getString(R.string.copy), p, tint = p.muted) {
                            haptic(this)
                            copyText(NumeralFormatter.localizeDigits(entry.result, numeralStyle))
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(dp(this@openHistorySheet, 32), dp(this@openHistorySheet, 32))
                        },
                    )
                }
                addView(topRow)

                val metaRow = LinearLayout(this@openHistorySheet).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    if (entry.note.isNotBlank()) {
                        val notePill = TextView(this@openHistorySheet).apply {
                            text = entry.note
                            textSize = 11.5f
                            setTextColor(p.gold)
                            setPadding(dp(this@openHistorySheet, 8), dp(this@openHistorySheet, 2), dp(this@openHistorySheet, 8), dp(this@openHistorySheet, 2))
                            background = SahlUi.shape(p.surface, dp(this@openHistorySheet, 10), dp(this@openHistorySheet, 1), p.gold)
                        }
                        addView(notePill, lp(WRAP_CONTENT, WRAP_CONTENT, end = dp(this@openHistorySheet, 8)))
                    }
                    addView(
                        SahlUi.label(this@openHistorySheet, formatRelativeTime(entry.timestamp), p, 11f, color = p.muted),
                        lp(0, WRAP_CONTENT, 1f),
                    )
                    addView(
                        SahlUi.chip(this@openHistorySheet, getString(R.string.reuse_expression), p, selected = false) {
                            haptic(this)
                            expression = entry.expression
                            justEvaluated = false
                            activeTab = MainActivity.Tab.CALC
                            dialog.dismiss()
                            renderTabBar()
                            renderActiveTab()
                        }.apply {
                            textSize = 11f
                            minHeight = dp(this@openHistorySheet, 26)
                            setPadding(dp(this@openHistorySheet, 10), dp(this@openHistorySheet, 2), dp(this@openHistorySheet, 10), dp(this@openHistorySheet, 2))
                        },
                    )
                }
                addView(metaRow, lp(top = dp(this@openHistorySheet, 6)))

                isClickable = true
                isFocusable = true
                setOnClickListener {
                    haptic(this)
                    val clean = entry.result.replace(",", "").replace('−', '-')
                    expression = clean
                    justEvaluated = true
                    activeTab = MainActivity.Tab.CALC
                    dialog.dismiss()
                    renderTabBar()
                    renderActiveTab()
                }
                if (origIdx >= 0) {
                    setOnLongClickListener {
                        haptic(this)
                        openHistoryEntryOptions(origIdx, entry) {
                            renderList(searchField.text?.toString().orEmpty())
                            if (activeTab == MainActivity.Tab.CALC) renderActiveTab()
                        }
                        true
                    }
                }
            }
            listContainer.addView(item, lp(top = if (displayIdx > 0) dp(this, 8) else 0))
        }
    }

    renderList("")
    watch(searchField) { renderList(it) }
    dialog = SahlUi.bottomSheet(this, getString(R.string.history), col, headerAction = clearBtn)
}

private fun MainActivity.openHistoryEntryOptions(origIdx: Int, entry: HistoryEntry, onChanged: () -> Unit) {
    SahlUi.optionsSheet(
        this,
        entry.expression,
        listOf(
            SahlUi.Option(getString(R.string.history_edit_note), R.drawable.ic_edit) {
                openEditNoteSheet(origIdx, entry.note, onChanged)
            },
            SahlUi.Option(
                getString(if (entry.pinned) R.string.history_unpin else R.string.history_pin),
                if (entry.pinned) R.drawable.ic_star else R.drawable.ic_star_outline,
            ) {
                HistoryStore.togglePin(this, origIdx)
                onChanged()
            },
            SahlUi.Option(getString(R.string.delete_entry), R.drawable.ic_delete) {
                HistoryStore.removeAt(this, origIdx)
                onChanged()
            },
        ),
    )
}

private fun MainActivity.openEditNoteSheet(origIdx: Int, currentNote: String, onChanged: () -> Unit) {
    val field = SahlUi.textField(this, getString(R.string.history_note_hint), p).apply {
        setText(currentNote)
        setSelection(text.length)
    }
    SahlUi.bottomSheet(
        this,
        getString(R.string.history_edit_note),
        field,
        actions = listOf(
            SahlUi.Action(getString(R.string.cancel)),
            SahlUi.Action(getString(R.string.history_save_note), primary = true) {
                HistoryStore.updateNote(this, origIdx, field.text?.toString().orEmpty())
                onChanged()
            },
        ),
    )
}

private fun MainActivity.formatRelativeTime(tsMs: Long): String {
    if (tsMs <= 0L) return ""
    val diffSec = ((System.currentTimeMillis() - tsMs) / 1000L).coerceAtLeast(0L)
    val diffMin = diffSec / 60L
    val diffHr = diffMin / 60L
    val diffDay = diffHr / 24L
    return when {
        diffMin < 1L -> getString(R.string.history_time_now)
        diffMin < 60L -> getString(R.string.history_time_min_fmt, NumeralFormatter.localizeDigits(diffMin.toString(), numeralStyle))
        diffHr < 24L -> getString(R.string.history_time_hr_fmt, NumeralFormatter.localizeDigits(diffHr.toString(), numeralStyle))
        else -> getString(R.string.history_time_day_fmt, NumeralFormatter.localizeDigits(diffDay.toString(), numeralStyle))
    }
}

// ------------------------------------------------------------------ SETTINGS SHEET

internal fun MainActivity.openSettingsSheet() {
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    lateinit var sheet: Dialog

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
