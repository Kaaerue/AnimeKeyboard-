package com.said.animekeyboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class AnimeKeyboardService : InputMethodService(), KeyboardView.Listener, ExtrasPanel.Host {

    private enum class Kana { OFF, HIRAGANA, KATAKANA }

    private lateinit var prefs: Prefs
    private lateinit var root: LinearLayout
    private lateinit var themedBg: ThemedBackground
    private lateinit var keyboard: KeyboardView
    private lateinit var panel: ExtrasPanel
    private lateinit var kanaButton: TextView
    private lateinit var settingsButton: TextView
    private val toolButtons = LinkedHashMap<ExtrasPanel.Tab, TextView>()

    private var currentTab: ExtrasPanel.Tab? = null
    private var kana = Kana.OFF
    private val romaji = RomajiConverter()

    private val clips = ArrayList<String>()
    private var clipboard: ClipboardManager? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { captureClip() }

    private var bgBitmap: Bitmap? = null
    private var bgStamp = 0L

    // ------------------------------------------------------------ lifecycle

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clipboard?.removePrimaryClipChangedListener(clipListener)
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        themedBg = ThemedBackground(prefs.theme.background, null, 0)

        keyboard = KeyboardView(this).also { it.listener = this }
        panel = ExtrasPanel(this, this).also { it.visibility = View.GONE }

        val frame = FrameLayout(this).apply {
            addView(keyboard, FrameLayout.LayoutParams(MATCH, WRAP))
            addView(panel, FrameLayout.LayoutParams(MATCH, MATCH))
        }

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = themedBg
            addView(buildToolbar(), LinearLayout.LayoutParams(MATCH, dp(42)))
            addView(frame, LinearLayout.LayoutParams(MATCH, WRAP))
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.setPadding(0, 0, 0, nav.bottom)
            insets
        }

        applyPrefs()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!ready()) return
        applyPrefs()
        hidePanel()
        romaji.reset()

        val inputType = info?.inputType ?: 0
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val isPassword = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            )

        if (!restarting) {
            if (kana != Kana.OFF && (isPassword || cls != InputType.TYPE_CLASS_TEXT)) setKana(Kana.OFF)
            if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) {
                keyboard.showSymbols()
            } else {
                keyboard.showLetters()
            }
        }
        keyboard.enterLabel = enterLabelFor(info)
        updateAutoCaps()
        captureClip()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        romaji.reset()
        if (ready()) hidePanel()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd,
        )
        // kursor dipindah dari luar: composing dibatalkan oleh aplikasi
        if (romaji.hasPending() && candidatesStart == -1 && candidatesEnd == -1) romaji.reset()
        if (ready()) updateAutoCaps()
    }

    private fun ready() = ::keyboard.isInitialized && ::panel.isInitialized && ::prefs.isInitialized

    // --------------------------------------------------------------- theming

    private fun applyPrefs() {
        val t = prefs.theme
        val bmp = loadBackground()
        themedBg.update(t.background, bmp, prefs.bgDim)

        keyboard.theme = t
        keyboard.translucent = bmp != null
        keyboard.keyHeightDp = prefs.keyHeight
        keyboard.numberRow = prefs.numberRow
        keyboard.popEffect = prefs.popEffect
        keyboard.hapticOn = prefs.haptic
        keyboard.soundOn = prefs.sound
        keyboard.spaceLabel = spaceLabelFor(kana)

        panel.applyTheme(t, bmp != null)
        updateToolbar()
    }

    private fun loadBackground(): Bitmap? {
        val f = Prefs.backgroundFile(this)
        if (!f.exists()) {
            bgBitmap = null
            bgStamp = 0L
            return null
        }
        if (f.lastModified() != bgStamp) {
            bgBitmap = try {
                BitmapFactory.decodeFile(f.path)
            } catch (e: Throwable) {
                null
            }
            bgStamp = f.lastModified()
        }
        return bgBitmap
    }

    // --------------------------------------------------------------- toolbar

    private fun buildToolbar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
        }

        fun add(label: String, sizeSp: Float, onClick: () -> Unit): TextView {
            val tv = TextView(this).apply {
                text = label
                textSize = sizeSp
                gravity = Gravity.CENTER
                maxLines = 1
                setOnClickListener { onClick() }
            }
            bar.addView(
                tv,
                LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) },
            )
            return tv
        }

        toolButtons.clear()
        toolButtons[ExtrasPanel.Tab.KAOMOJI] = add("(^ω^)", 15f) { togglePanel(ExtrasPanel.Tab.KAOMOJI) }
        toolButtons[ExtrasPanel.Tab.PHRASES] = add("💬", 18f) { togglePanel(ExtrasPanel.Tab.PHRASES) }
        toolButtons[ExtrasPanel.Tab.CLIPBOARD] = add("📋", 18f) { togglePanel(ExtrasPanel.Tab.CLIPBOARD) }
        toolButtons[ExtrasPanel.Tab.STYLE] = add("✨", 18f) { togglePanel(ExtrasPanel.Tab.STYLE) }
        kanaButton = add("A", 18f) { cycleKana() }
        settingsButton = add("⚙", 18f) { openSettings() }
        return bar
    }

    private fun updateToolbar() {
        if (!::kanaButton.isInitialized) return
        val t = prefs.theme
        val fg = if (prefs.hasBackground) Color.WHITE else t.text
        for ((tab, btn) in toolButtons) styleToolButton(btn, tab == currentTab, t, fg)
        kanaButton.text = when (kana) {
            Kana.OFF -> "A"
            Kana.HIRAGANA -> "あ"
            Kana.KATAKANA -> "ア"
        }
        styleToolButton(kanaButton, kana != Kana.OFF, t, fg)
        styleToolButton(settingsButton, false, t, fg)
    }

    private fun styleToolButton(btn: TextView, active: Boolean, t: KeyTheme, fg: Int) {
        val r = dpF(12f)
        btn.setTextColor(if (active) t.onAccent else fg)
        btn.background = if (active) {
            GradientDrawable().apply {
                cornerRadius = r
                setColor(t.accent)
            }
        } else {
            val normal = GradientDrawable().apply {
                cornerRadius = r
                setColor(Color.TRANSPARENT)
            }
            val pressed = GradientDrawable().apply {
                cornerRadius = r
                setColor(withAlpha(t.accent, 90))
            }
            StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), pressed)
                addState(intArrayOf(), normal)
            }
        }
    }

    // ---------------------------------------------------------------- panels

    private fun togglePanel(tab: ExtrasPanel.Tab) {
        if (currentTab == tab) hidePanel() else showPanel(tab)
    }

    private fun showPanel(tab: ExtrasPanel.Tab) {
        flushRomaji()
        currentTab = tab
        panel.show(tab)
        panel.visibility = View.VISIBLE
        keyboard.visibility = View.INVISIBLE
        updateToolbar()
    }

    private fun hidePanel() {
        currentTab = null
        panel.visibility = View.GONE
        keyboard.visibility = View.VISIBLE
        updateToolbar()
    }

    private fun openSettings() {
        val i = Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(i)
    }

    // ------------------------------------------------------------- kana mode

    private fun cycleKana() {
        setKana(
            when (kana) {
                Kana.OFF -> Kana.HIRAGANA
                Kana.HIRAGANA -> Kana.KATAKANA
                Kana.KATAKANA -> Kana.OFF
            },
        )
    }

    private fun setKana(k: Kana) {
        flushRomaji()
        kana = k
        keyboard.spaceLabel = spaceLabelFor(k)
        keyboard.showLetters()
        updateToolbar()
        updateAutoCaps()
    }

    private fun spaceLabelFor(k: Kana) = when (k) {
        Kana.OFF -> "English"
        Kana.HIRAGANA -> "ひらがな"
        Kana.KATAKANA -> "カタカナ"
    }

    private fun toKanaOutput(s: String): String =
        if (kana == Kana.KATAKANA) RomajiConverter.toKatakana(s) else s

    private fun updateComposing() {
        val ic = currentInputConnection ?: return
        val p = romaji.pending
        ic.setComposingText(p, 1)
        if (p.isEmpty()) ic.finishComposingText()
    }

    private fun flushRomaji() {
        if (!romaji.hasPending()) return
        val out = romaji.flush()
        currentInputConnection?.commitText(toKanaOutput(out), 1)
    }

    private fun typeRomaji(c: Char) {
        val ic = currentInputConnection ?: return
        val out = romaji.feed(c)
        if (out.isNotEmpty()) ic.commitText(toKanaOutput(out), 1)
        updateComposing()
    }

    private fun kanaPunctuation(text: String): String = when (text) {
        "," -> "、"
        "." -> "。"
        "-" -> "ー"
        "?" -> "？"
        "!" -> "！"
        else -> text
    }

    // ---------------------------------------------- KeyboardView.Listener

    override fun onText(text: String) {
        val ic = currentInputConnection ?: return
        if (kana != Kana.OFF && text.length == 1 && text[0].code < 128 && text[0].isLetter()) {
            typeRomaji(text[0])
            return
        }
        flushRomaji()
        ic.commitText(if (kana != Kana.OFF) kanaPunctuation(text) else text, 1)
        updateAutoCaps()
    }

    override fun onDelete() {
        if (romaji.hasPending()) {
            romaji.backspace()
            updateComposing()
            return
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        updateAutoCaps()
    }

    override fun onSpace() {
        flushRomaji()
        currentInputConnection?.commitText(" ", 1)
        updateAutoCaps()
    }

    override fun onEnter() {
        flushRomaji()
        val info = currentInputEditorInfo
        val opts = info?.imeOptions ?: 0
        val action = opts and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    // ------------------------------------------------- ExtrasPanel.Host

    override fun insertText(text: String) {
        flushRomaji()
        currentInputConnection?.commitText(text, 1)
        updateAutoCaps()
    }

    override fun applyStyle(style: TextStyle) {
        val ic = currentInputConnection ?: return
        flushRomaji()
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText(style.transform(selected.toString()), 1)
            return
        }
        val before = ic.getTextBeforeCursor(300, 0)?.toString().orEmpty()
        val chunk = before.substring(before.lastIndexOf('\n') + 1)
        if (chunk.isEmpty()) return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(chunk.length, 0)
        ic.commitText(style.transform(chunk), 1)
        ic.endBatchEdit()
    }

    override fun onBack() = hidePanel()

    override fun clipboardItems(): List<String> = clips.toList()

    override fun clearClipboard() {
        clips.clear()
    }

    override fun customPhrases(): List<String> =
        prefs.customPhrases.lines().map { it.trim() }.filter { it.isNotEmpty() }

    // --------------------------------------------------------------- helpers

    private fun captureClip() {
        val cm = clipboard ?: return
        val clip = try {
            cm.primaryClip
        } catch (e: Exception) {
            null
        } ?: return
        if (clip.itemCount == 0) return
        if (Build.VERSION.SDK_INT >= 33 &&
            clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
        ) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString()?.trim().orEmpty()
        if (text.isEmpty() || text.length > 2000) return
        clips.remove(text)
        clips.add(0, text)
        while (clips.size > 20) clips.removeAt(clips.lastIndex)
    }

    private fun updateAutoCaps() {
        if (!ready()) return
        val info = currentInputEditorInfo
        if (info == null || kana != Kana.OFF || info.inputType == InputType.TYPE_NULL) {
            keyboard.setAutoShift(false)
            return
        }
        val ic = currentInputConnection ?: return
        keyboard.setAutoShift(ic.getCursorCapsMode(info.inputType) != 0)
    }

    private fun enterLabelFor(info: EditorInfo?): String {
        val opts = info?.imeOptions ?: 0
        if ((opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "⏎"
        return when (opts and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> "🔍"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_GO -> "➜"
            EditorInfo.IME_ACTION_NEXT -> "→"
            EditorInfo.IME_ACTION_DONE -> "✓"
            else -> "⏎"
        }
    }
}
