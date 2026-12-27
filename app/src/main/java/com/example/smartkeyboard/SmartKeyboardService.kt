package com.example.smartkeyboard

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView

class SmartKeyboardService : InputMethodService() {

    private var isRussian = true
    private var isCaps = false
    private var currentMode = "LETTERS" // LETTERS, EMOJI, CLIPBOARD
    private var currentWord = StringBuilder()
    private val clipboardHistory = mutableListOf<String>()

    private lateinit var rootLayout: LinearLayout
    private lateinit var topBarContainer: LinearLayout
    private lateinit var mainBodyContainer: LinearLayout

    private val dictionary = listOf(
        "привет", "как", "дела", "хорошо", "спасибо", "пожалуйста", "сегодня", "завтра",
        "работа", "дом", "время", "человек", "можно", "нужно", "очень", "сейчас", "будет",
        "когда", "потому", "чтобы", "только", "просто", "вопрос", "ответ", "телефон",
        "клавиатура", "сообщение", "написать", "сделать", "встреча", "деньги", "город",
        "hello", "how", "are", "you", "thanks", "please", "today", "tomorrow", "good", "work"
    )

    private val emojiList = listOf(
        "😀","😃","😄","😁","😆","😅","😂","🤣","😊","😇","🙂","🙃","😉","😌","😍","🥰",
        "😘","😗","😙","😚","😋","😛","😝","😜","🤪","🤨","🧐","🤓","😎","🤩","🥳","😏",
        "😒","😞","😔","😟","😕","🙁","☹️","😣","😖","😫","😩","🥺","😢","😭","😤","😠",
        "😡","🤬","🤯","😳","🥵","🥶","😱","😨","😰","😥","😓","🤗","🤔","🤭","🤫","🤥",
        "😶","😐","😑","😬","🙄","😯","😦","😧","😮","😲","🥱","😴","🤤","😪","😵","🤐",
        "🥴","🤢","🤮","🤧","😷","🤒","🤕","🤑","🤠","😈","👿","👹","👺","🤡","💩","👻",
        "💀","☠️","👽","👾","🤖","🎃","😺","😸","😹","😻","😼","😽","🙀","😿","😾","❤️",
        "🧡","💛","💚","💙","💜","🖤","🤍","🤎","💔","❣️","💕","💞","💓","💗","💖","💘",
        "💝","👍","👎","👊","✊","🤛","🤜","🤞","✌️","🤟","🤘","👌","🤏","👈","👉","👆",
        "👇","☝️","✋","🤚","🖐️","🖖","👋","🤙","💪","🙏","🔥","✨","🎉","💯","🚀","⭐"
    )

    private val ruRows = listOf(
        listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"),
        listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
        listOf("⇧", "я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "⌫"),
        listOf("😊", "🌐", "📋", "Пробел", ".", "↵")
    )

    private val enRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("⇧", "z", "x", "c", "v", "b", "n", "m", "⌫"),
        listOf("😊", "🌐", "📋", "Пробел", ".", "↵")
    )

    override fun onCreateInputView(): View {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(4, 6, 4, 8)
        }
        topBarContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 95)
        }
        mainBodyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        rootLayout.addView(topBarContainer)
        rootLayout.addView(mainBodyContainer)

        setupClipboardListener()
        renderKeyboard()
        return rootLayout
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        currentWord.clear()
        currentMode = "LETTERS"
        syncCurrentClipboard()
        renderKeyboard()
    }

    private fun setupClipboardListener() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.addPrimaryClipChangedListener { syncCurrentClipboard() }
    }

    private fun syncCurrentClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.text?.toString()
        if (!text.isNullOrBlank() && !clipboardHistory.contains(text)) {
            clipboardHistory.add(0, text)
            if (clipboardHistory.size > 15) clipboardHistory.removeAt(clipboardHistory.lastIndex)
        }
    }

    private fun getThemeColors(): Triple<Int, Int, Int> {
        val prefs = getSharedPreferences("SmartKeyboardPrefs", Context.MODE_PRIVATE)
        return when (prefs.getString("theme", "light")) {
            "dark" -> Triple(Color.parseColor("#141414"), Color.parseColor("#2B2B2B"), Color.WHITE)
            "cyber" -> Triple(Color.parseColor("#0B032D"), Color.parseColor("#251659"), Color.parseColor("#00F5D4"))
            else -> Triple(Color.parseColor("#E5E9F0"), Color.WHITE, Color.parseColor("#1E1E1E"))
        }
    }

    private fun renderKeyboard() {
        val (bgColor, keyColor, textColor) = getThemeColors()
        rootLayout.setBackgroundColor(bgColor)
        renderTopBar(keyColor, textColor)
        mainBodyContainer.removeAllViews()

        when (currentMode) {
            "LETTERS" -> renderLetters(keyColor, textColor)
            "EMOJI" -> renderEmojiPanel(keyColor, textColor)
            "CLIPBOARD" -> renderClipboardPanel(keyColor, textColor)
        }
    }

    private fun renderTopBar(keyColor: Int, textColor: Int) {
        topBarContainer.removeAllViews()
        val prefs = getSharedPreferences("SmartKeyboardPrefs", Context.MODE_PRIVATE)
        val t9Enabled = prefs.getBoolean("t9_enabled", true)

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
        }
        val innerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        if (t9Enabled && currentWord.isNotEmpty() && currentMode == "LETTERS") {
            val query = currentWord.toString().lowercase()
            val matches = dictionary.filter { it.startsWith(query) }.take(5)
            for (word in matches) {
                val displayWord = if (currentWord[0].isUpperCase()) word.replaceFirstChar { it.uppercase() } else word
                innerRow.addView(createChipButton(displayWord, keyColor, textColor) {
                    val ic = currentInputConnection
                    ic?.deleteSurroundingText(currentWord.length, 0)
                    ic?.commitText("$displayWord ", 1)
                    currentWord.clear()
                    renderTopBar(keyColor, textColor)
                })
            }
        } else {
            innerRow.addView(createChipButton("⌨️ Буквы", keyColor, textColor) {
                currentMode = "LETTERS"; renderKeyboard()
            })
            innerRow.addView(createChipButton("😊 Эмодзи", keyColor, textColor) {
                currentMode = "EMOJI"; renderKeyboard()
            })
            innerRow.addView(createChipButton("📋 Буфер", keyColor, textColor) {
                syncCurrentClipboard(); currentMode = "CLIPBOARD"; renderKeyboard()
            })
        }

        scroll.addView(innerRow)
        topBarContainer.addView(scroll)
    }

    private fun createChipButton(label: String, bg: Int, fg: Int, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(fg)
            textSize = 13f
            isAllCaps = false
            setPadding(24, 0, 24, 0)
            background = GradientDrawable().apply {
                setColor(bg)
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 75).apply {
                setMargins(6, 4, 6, 4)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun renderLetters(keyColor: Int, textColor: Int) {
        val rows = if (isRussian) ruRows else enRows
        for (row in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 3, 0, 3)
                }
            }
            for (key in row) {
                val btn = Button(this).apply {
                    text = if (isCaps && key.length == 1) key.uppercase() else key
                    setTextColor(textColor)
                    textSize = 16f
                    isAllCaps = false
                    setPadding(0, 0, 0, 0)
                    background = GradientDrawable().apply {
                        setColor(keyColor)
                        cornerRadius = 14f
                    }
                    val weight = when (key) {
                        "Пробел" -> 3.8f
                        "⇧", "⌫" -> 1.4f
                        else -> 1f
                    }
                    layoutParams = LinearLayout.LayoutParams(0, 118, weight).apply {
                        setMargins(3, 0, 3, 0)
                    }
                    setOnClickListener { onKeyAction(key) }
                }
                rowLayout.addView(btn)
            }
            mainBodyContainer.addView(rowLayout)
        }
    }

    private fun renderEmojiPanel(keyColor: Int, textColor: Int) {
