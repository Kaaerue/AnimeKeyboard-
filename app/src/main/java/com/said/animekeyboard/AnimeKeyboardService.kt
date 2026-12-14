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
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import kotlin.math.abs
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class AnimeKeyboardService : InputMethodService(), KeyboardView.Listener, ExtrasPanel.Host {

    private enum class Kana { OFF, HIRAGANA, KATAKANA }

    private lateinit var prefs: Prefs
    private lateinit var keySounds: KeySounds
    private lateinit var userDict: UserDict
    private lateinit var root: LinearLayout
    private lateinit var themedBg: ThemedBackground
    private lateinit var keyboard: KeyboardView
    private lateinit var panel: ExtrasPanel
    private lateinit var toolbar: LinearLayout
    private lateinit var suggestBar: LinearLayout
    private lateinit var kanaButton: TextView
    private lateinit var settingsButton: IconView
    private val toolButtons = LinkedHashMap<ExtrasPanel.Tab, IconView>()
    private val suggestViews = ArrayList<TextView>()
    private var currentSuggestions: List<Pair<String, () -> Unit>> = emptyList()

    private var currentTab: ExtrasPanel.Tab? = null
    private var kana = Kana.OFF
    private val romaji = RomajiConverter()

    // pelacakan kata Jepang yang sedang diketik (untuk saran kanji)
    private val kanaRaw = StringBuilder()
    private var kanaTextLen = 0

    // koreksi otomatis terakhir (asli, hasil) supaya bisa dibatalkan dengan backspace
    private var undoCorrection: Pair<String, String>? = null
    private var suggestAllowed = true

    private val clips = ArrayList<String>()
    private var clipboard: ClipboardManager? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { captureClip() }

    private var bgBitmap: Bitmap? = null
    private var bgStamp = 0L

    // ------------------------------------------------------------ lifecycle

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        keySounds = KeySounds(this)
        userDict = UserDict(this)
        Suggester.load(this)
        clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clipboard?.removePrimaryClipChangedListener(clipListener)
        if (::keySounds.isInitialized) keySounds.release()
        if (::userDict.isInitialized) userDict.save()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        themedBg = ThemedBackground(prefs.theme.background, null, 0)

        keyboard = KeyboardView(this).also {
            it.listener = this
            it.sounds = keySounds
        }
        panel = ExtrasPanel(this, this).also { it.visibility = View.GONE }

        val frame = FrameLayout(this).apply {
            addView(keyboard, FrameLayout.LayoutParams(MATCH, WRAP))
            addView(panel, FrameLayout.LayoutParams(MATCH, MATCH))
        }

        // satu baris di atas keyboard: ikon alat, atau saran kata saat mengetik
        val barFrame = FrameLayout(this).apply {
            addView(buildToolbar(), FrameLayout.LayoutParams(MATCH, MATCH))
            addView(
                buildSuggestBar().also { it.visibility = View.GONE },
                FrameLayout.LayoutParams(MATCH, MATCH),
            )
        }

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = themedBg
            addView(barFrame, LinearLayout.LayoutParams(MATCH, dp(42)))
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
        romaji.reset()
        resetKanaTracking()
        undoCorrection = null

        val inputType = info?.inputType ?: 0
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val isPassword = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            )
        val isUriOrEmail = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_URI ||
                variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            )
        suggestAllowed = cls == InputType.TYPE_CLASS_TEXT && !isPassword && !isUriOrEmail &&
            (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0

        hidePanel()

        if (!restarting) {
            if (kana != Kana.OFF && (isPassword || cls != InputType.TYPE_CLASS_TEXT)) setKana(Kana.OFF)
            if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) {
                keyboard.showSymbols()
            } else {
                keyboard.showLetters()
            }
        }
        keyboard.enterIcon = enterIconFor(info)
        updateAutoCaps()
        updateSuggestions()
        captureClip()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        romaji.reset()
        resetKanaTracking()
        undoCorrection = null
        userDict.save()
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
        if (newSelStart != newSelEnd) resetKanaTracking()
        if (ready()) {
            updateAutoCaps()
            if (kana == Kana.OFF) updateSuggestions()
        }
    }

    private fun ready() =
        ::keyboard.isInitialized && ::panel.isInitialized && ::prefs.isInitialized &&
            ::suggestBar.isInitialized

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
        keyboard.spaceLabel = spaceLabelFor(kana)
        keySounds.configure(prefs.soundPack, prefs.soundVolume)
        userDict.reloadIfClean()

        panel.applyTheme(t, bmp != null)
        updateToolbar()
        styleSuggestBar()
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

        fun lp() = LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) }

        fun addIcon(icon: Icon, onClick: () -> Unit): IconView {
            val v = IconView(this, icon).apply { setOnClickListener { onClick() } }
            bar.addView(v, lp())
            return v
        }

        toolButtons.clear()
        toolButtons[ExtrasPanel.Tab.EMOJI] = addIcon(Icon.EMOJI) { togglePanel(ExtrasPanel.Tab.EMOJI) }
        toolButtons[ExtrasPanel.Tab.KAOMOJI] = addIcon(Icon.KAOMOJI) { togglePanel(ExtrasPanel.Tab.KAOMOJI) }
        toolButtons[ExtrasPanel.Tab.PHRASES] = addIcon(Icon.CHAT) { togglePanel(ExtrasPanel.Tab.PHRASES) }
        toolButtons[ExtrasPanel.Tab.CLIPBOARD] = addIcon(Icon.CLIPBOARD) { togglePanel(ExtrasPanel.Tab.CLIPBOARD) }
        toolButtons[ExtrasPanel.Tab.STYLE] = addIcon(Icon.SPARKLE) { togglePanel(ExtrasPanel.Tab.STYLE) }

        kanaButton = TextView(this).apply {
            text = "A"
            textSize = 18f
            gravity = Gravity.CENTER
            setOnClickListener { cycleKana() }
        }
        bar.addView(kanaButton, lp())

        settingsButton = addIcon(Icon.GEAR) { openSettings() }
        toolbar = bar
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

    private fun styleToolButton(btn: View, active: Boolean, t: KeyTheme, fg: Int) {
        val color = if (active) t.onAccent else fg
        when (btn) {
            is IconView -> btn.tint = color
            is TextView -> btn.setTextColor(color)
        }
        val r = dpF(12f)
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

    // ----------------------------------------------------------- saran kata

    private fun buildSuggestBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        suggestViews.clear()
        for (i in 0 until 3) {
            val tv = TextView(this).apply {
                textSize = 17f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(6), 0, dp(6), 0)
                setOnClickListener { currentSuggestions.getOrNull(i)?.second?.invoke() }
            }
            suggestViews.add(tv)
            bar.addView(tv, LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        suggestBar = bar
        return bar
    }

    private fun styleSuggestBar() {
        if (!::suggestBar.isInitialized) return
        val t = prefs.theme
        val translucent = prefs.hasBackground
        val r = dpF(10f)
        for (tv in suggestViews) {
            tv.setTextColor(t.text)
            val normal = GradientDrawable().apply {
                cornerRadius = r
                setColor(withAlpha(t.key, if (translucent) 205 else 255))
            }
            val pressed = GradientDrawable().apply {
                cornerRadius = r
                setColor(t.keyPressed)
            }
            tv.background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), pressed)
                addState(intArrayOf(), normal)
            }
        }
    }

    private fun showSuggestions(list: List<Pair<String, () -> Unit>>) {
        currentSuggestions = list
        if (list.isEmpty()) {
            suggestBar.visibility = View.GONE
            toolbar.visibility = View.VISIBLE
            return
        }
        toolbar.visibility = View.GONE
        suggestBar.visibility = View.VISIBLE
        for (i in suggestViews.indices) {
            val s = list.getOrNull(i)
            suggestViews[i].text = s?.first ?: ""
            suggestViews[i].visibility = if (s != null) View.VISIBLE else View.INVISIBLE
        }
    }

    private fun updateSuggestions() {
        if (!ready()) return
        if (!prefs.suggestOn || !suggestAllowed || currentTab != null) {
            showSuggestions(emptyList())
            return
        }
        showSuggestions(if (kana != Kana.OFF) kanaSuggestions() else wordSuggestions())
    }

    private fun wordSuggestions(): List<Pair<String, () -> Unit>> {
        val ic = currentInputConnection ?: return emptyList()
        val before = ic.getTextBeforeCursor(32, 0)?.toString() ?: return emptyList()
        val word = Suggester.trailingWord(before)
        if (word.isEmpty()) return emptyList()
        // kata pribadi (yang sering kamu ketik) didahulukan, sisanya dari kamus bawaan
        val mine = if (prefs.learnWords) userDict.suggest(word, 2) else emptyList()
        val base = Suggester.suggest(word, prefs.suggestLang, 3)
        val seen = HashSet<String>()
        val merged = ArrayList<String>()
        for (c in mine + base) {
            if (seen.add(c.lowercase())) merged.add(c)
            if (merged.size >= 3) break
        }
        return merged.map { cand ->
            val cased = Suggester.applyCase(word, cand)
            cased to { replaceWord(word.length, "$cased ") }
        }
    }

    /** Catat kata yang baru selesai diketik ke kamus pribadi (tidak di kolom password/email/URL). */
    private fun learnWord() {
        if (!prefs.learnWords || !prefs.suggestOn || !suggestAllowed || kana != Kana.OFF) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(40, 0)?.toString() ?: return
        val word = Suggester.trailingWord(before)
        if (word.length < 3 || word.length > 24 || !word.all { it.isLetter() }) return
        val rest = before.substring(0, before.length - word.length).trimEnd()
        val sentenceStart = rest.isEmpty() || rest.last() in ".!?\n"
        val cap = !sentenceStart && word[0].isUpperCase() && word.drop(1).any { it.isLowerCase() }
        userDict.learn(word, cap)
    }

    private fun replaceWord(deleteLen: Int, text: String) {
        val ic = currentInputConnection ?: return
        undoCorrection = null
        ic.beginBatchEdit()
        ic.deleteSurroundingText(deleteLen, 0)
        ic.commitText(text, 1)
        ic.endBatchEdit()
        updateAutoCaps()
        updateSuggestions()
    }

    private fun kanaSuggestions(): List<Pair<String, () -> Unit>> {
        val raw = kanaRaw.toString()
        if (raw.isEmpty()) return emptyList()
        return Suggester.suggestJa(raw, kana == Kana.KATAKANA, 3).map { cand ->
            cand to { applyJaCandidate(cand) }
        }
    }

    private fun applyJaCandidate(candidate: String) {
        val ic = currentInputConnection ?: return
        flushRomaji() // sisa romaji ikut jadi teks, panjangnya tercatat di kanaTextLen
        ic.beginBatchEdit()
        ic.deleteSurroundingText(kanaTextLen, 0)
        ic.commitText(candidate, 1)
        ic.endBatchEdit()
        resetKanaTracking()
        updateSuggestions()
    }

    private fun resetKanaTracking() {
        kanaRaw.setLength(0)
        kanaTextLen = 0
    }

    /** Ganti kata yang salah ketik dengan kata kamus terdekat. True kalau ada yang diganti. */
    private fun tryAutocorrect(): Boolean {
        val ic = currentInputConnection ?: return false
        val before = ic.getTextBeforeCursor(32, 0)?.toString() ?: return false
        val word = Suggester.trailingWord(before)
        if (word.length < 4 || word[0].isUpperCase() || !word.all { it.isLetter() }) return false
        if (userDict.knows(word)) return false
        val fix = Suggester.correct(word, prefs.suggestLang) ?: return false
        val cased = Suggester.applyCase(word, fix)
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(cased, 1)
        ic.endBatchEdit()
        undoCorrection = word to cased
        return true
    }

    // ---------------------------------------------------------------- panels

    private fun togglePanel(tab: ExtrasPanel.Tab) {
        if (currentTab == tab) hidePanel() else showPanel(tab)
    }

    private fun showPanel(tab: ExtrasPanel.Tab) {
        flushRomaji()
        resetKanaTracking()
        currentTab = tab
        panel.show(tab)
        panel.visibility = View.VISIBLE
        keyboard.visibility = View.INVISIBLE
        updateToolbar()
        updateSuggestions()
    }

    private fun hidePanel() {
        currentTab = null
        panel.visibility = View.GONE
        keyboard.visibility = View.VISIBLE
        updateToolbar()
        updateSuggestions()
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
        resetKanaTracking()
        kana = k
        keyboard.spaceLabel = spaceLabelFor(k)
        keyboard.showLetters()
        updateToolbar()
        updateAutoCaps()
        updateSuggestions()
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
        val converted = toKanaOutput(romaji.flush())
        currentInputConnection?.commitText(converted, 1)
        kanaTextLen += converted.length
    }

    private fun typeRomaji(c: Char) {
        val ic = currentInputConnection ?: return
        kanaRaw.append(c.lowercaseChar())
        val out = romaji.feed(c)
        if (out.isNotEmpty()) {
            val converted = toKanaOutput(out)
            ic.commitText(converted, 1)
            kanaTextLen += converted.length
        }
        updateComposing()
        updateSuggestions()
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
        undoCorrection = null
        if (kana != Kana.OFF && text.length == 1 && text[0].code < 128 && text[0].isLetter()) {
            typeRomaji(text[0])
            return
        }
        flushRomaji()
        resetKanaTracking()
        if (text.length == 1 && !text[0].isLetterOrDigit()) learnWord()
        ic.commitText(if (kana != Kana.OFF) kanaPunctuation(text) else text, 1)
        updateAutoCaps()
        updateSuggestions()
    }

    override fun onDelete() {
        if (romaji.hasPending()) {
            romaji.backspace()
            if (kanaRaw.isNotEmpty()) kanaRaw.deleteCharAt(kanaRaw.length - 1)
            updateComposing()
            updateSuggestions()
            return
        }
        val undo = undoCorrection
        if (undo != null) {
            undoCorrection = null
            val ic = currentInputConnection
            val tail = undo.second + " "
            val before = ic?.getTextBeforeCursor(tail.length, 0)?.toString()
            if (ic != null && before == tail) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(tail.length, 0)
                ic.commitText(undo.first, 1)
                ic.endBatchEdit()
                updateAutoCaps()
                updateSuggestions()
                return
            }
        }
        resetKanaTracking()
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        updateAutoCaps()
        updateSuggestions()
    }

    override fun onSpace() {
        flushRomaji()
        val corrected = kana == Kana.OFF && suggestAllowed && prefs.autocorrect && tryAutocorrect()
        if (!corrected) {
            undoCorrection = null
            learnWord()
        }
        currentInputConnection?.commitText(" ", 1)
        resetKanaTracking()
        updateAutoCaps()
        updateSuggestions()
    }

    /** Geser di spasi: pindahkan kursor ke kiri (negatif) atau kanan (positif). */
    override fun onCursorMove(steps: Int) {
        if (steps == 0) return
        flushRomaji()
        resetKanaTracking()
        undoCorrection = null
        val key = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(abs(steps)) { sendDownUpKeyEvents(key) }
        updateAutoCaps()
        updateSuggestions()
    }

    /** Geser kiri di tombol hapus: hapus satu kata sebelum kursor. */
    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        flushRomaji()
        resetKanaTracking()
        undoCorrection = null
        if (!ic.getSelectedText(0).isNullOrEmpty()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        } else {
            val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
            var i = before.length
            while (i > 0 && before[i - 1].isWhitespace()) i--
            while (i > 0 && !before[i - 1].isWhitespace()) i--
            val n = before.length - i
            if (n > 0) ic.deleteSurroundingText(n, 0)
        }
        updateAutoCaps()
        updateSuggestions()
    }

    override fun onEnter() {
        flushRomaji()
        learnWord()
        resetKanaTracking()
        undoCorrection = null
        val info = currentInputEditorInfo
        val opts = info?.imeOptions ?: 0
        val action = opts and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
        updateSuggestions()
    }

    // ------------------------------------------------- ExtrasPanel.Host

    override fun insertText(text: String) {
        flushRomaji()
        resetKanaTracking()
        undoCorrection = null
        currentInputConnection?.commitText(text, 1)
        updateAutoCaps()
    }

    override fun applyStyle(style: TextStyle) {
        val ic = currentInputConnection ?: return
        flushRomaji()
        undoCorrection = null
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

    override fun pinnedClips(): List<String> = prefs.pinnedClips

    override fun togglePin(text: String) {
        val pinned = prefs.pinnedClips.toMutableList()
        if (pinned.remove(text)) {
            // dilepas: kembali ke riwayat biasa
            clips.remove(text)
            clips.add(0, text)
        } else {
            pinned.add(0, text)
            while (pinned.size > 30) pinned.removeAt(pinned.lastIndex)
            clips.remove(text)
        }
        prefs.pinnedClips = pinned
    }

    override fun clearClipboard() {
        clips.clear()
    }

    override fun customPhrases(): List<String> =
        prefs.customPhrases.lines().map { it.trim() }.filter { it.isNotEmpty() }

    override fun recentEmoji(): List<String> = prefs.recentEmoji

    override fun pushRecentEmoji(emoji: String) = prefs.pushRecentEmoji(emoji)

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
        if (text in prefs.pinnedClips) return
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

    private fun enterIconFor(info: EditorInfo?): Icon {
        val opts = info?.imeOptions ?: 0
        if ((opts and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return Icon.ENTER
        return when (opts and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> Icon.SEARCH
            EditorInfo.IME_ACTION_SEND -> Icon.SEND
            EditorInfo.IME_ACTION_GO -> Icon.GO
            EditorInfo.IME_ACTION_NEXT -> Icon.NEXT
            EditorInfo.IME_ACTION_DONE -> Icon.DONE
            else -> Icon.ENTER
        }
    }
}
