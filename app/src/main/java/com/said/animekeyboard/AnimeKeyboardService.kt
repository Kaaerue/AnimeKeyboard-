package com.said.animekeyboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import kotlin.math.abs
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Aplikasi terminal/SSH yang otomatis memakai baris Esc, Tab, Ctrl, Alt, dan panah. */
private val TERMINAL_APPS = setOf(
    "com.termux", "com.termux.nix", "org.connectbot", "com.sonelli.juicessh",
    "com.server.auditor.ssh.client", "jackpal.androidterm", "com.offsec.nethunter",
    "com.googlecode.android_scripting", "com.pdaxrom.cctools", "org.woltage.irssiconnectbot",
)

class AnimeKeyboardService : InputMethodService(), KeyboardView.Listener, ExtrasPanel.Host {

    private enum class Kana { OFF, HIRAGANA, KATAKANA }

    /** Tombol aksi cepat: ikon bawaan (icon != null) atau teks (あ⇄ア/teks cepat pengguna). */
    private class CustomTool(
        val icon: Icon?, val label: String, val desc: String, val action: () -> Unit,
    )

    private lateinit var prefs: Prefs
    private lateinit var keySounds: KeySounds
    private lateinit var userDict: UserDict
    private lateinit var nextWords: NextWords
    private lateinit var root: LinearLayout
    private var navBottom = 0
    private var sidePad = 0
    private lateinit var themedBg: ThemedBackground
    private lateinit var keyboard: KeyboardView
    private lateinit var panel: ExtrasPanel
    private lateinit var toolbar: LinearLayout
    private lateinit var inner: LinearLayout
    private lateinit var sideCol: LinearLayout
    private lateinit var sideExit: IconView
    private lateinit var sideSwitch: IconView
    private var oneHandButton: IconView? = null
    private var privateButton: IconView? = null
    private var globeButton: IconView? = null
    private val customButtons = ArrayList<View>()
    private var lastSpaceAt = 0L
    private var privateMode = false
    private var appliedToolbar: String? = null
    private var lastKbHeight = 0
    private lateinit var barLine: View
    private val toolDividers = ArrayList<View>()
    private var appliedOneHand: String? = null
    private var shortcuts: List<Pair<String, String>> = emptyList()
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
    /** Aplikasi minta tidak belajar dari ketikan (tab samaran/incognito). */
    private var noLearn = false
    /** Salinan dari kolom incognito, jangan masuk riwayat walau sudah pindah kolom. */
    private var skippedClip: String? = null
    private val suggestOk: Boolean get() = suggestAllowed && !privateMode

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
        nextWords = NextWords(this)
        Suggester.load(this)
        clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clipboard?.removePrimaryClipChangedListener(clipListener)
        if (::keySounds.isInitialized) keySounds.release()
        if (::userDict.isInitialized) userDict.save()
        if (::nextWords.isInitialized) nextWords.save()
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

        barLine = View(this)
        inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(barFrame, LinearLayout.LayoutParams(MATCH, dp(44)))
            addView(barLine, LinearLayout.LayoutParams(MATCH, dp(1)))
            addView(frame, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        sideCol = buildSideColumn()
        root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = themedBg
        }
        appliedOneHand = null

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            navBottom = nav.bottom
            v.setPadding(sidePad, 0, sidePad, navBottom)
            insets
        }

        applyPrefs()
        return root
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (ready()) {
            applyPrefs()
            keyboard.requestLayout()
        }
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

        noLearn = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0

        hidePanel()

        if (!restarting) {
            if (kana != Kana.OFF && (isPassword || cls != InputType.TYPE_CLASS_TEXT)) setKana(Kana.OFF)
            if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE ||
                cls == InputType.TYPE_CLASS_DATETIME
            ) {
                keyboard.showNumpad()
            } else {
                keyboard.showLetters()
            }
        }
        keyboard.terminalMode = when (prefs.terminalMode) {
            "on" -> true
            "off" -> false
            else -> info?.packageName in TERMINAL_APPS
        }
        if (!restarting) keyboard.resetModifiers()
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
        nextWords.save()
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
        val land = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        keyboard.keyHeightDp = if (land) prefs.landKeyHeight else prefs.keyHeight
        keyboard.keyTextScale = prefs.keyTextScale / 100f
        keyboard.numberRow = if (land) prefs.landNumberRow else prefs.numberRow
        val side = if (land) resources.displayMetrics.widthPixels * (100 - prefs.landWidth) / 200 else 0
        sidePad = side
        root.setPadding(sidePad, 0, sidePad, navBottom)
        keyboard.popEffect = prefs.popEffect
        keyboard.keyShape = prefs.keyShape
        keyboard.keyBorder = prefs.keyBorder
        keyboard.keyGapDp = prefs.keyGap
        keyboard.keyAlpha = prefs.keyAlpha
        keyboard.particleStyle = prefs.particleStyle
        keyboard.spaceHold = prefs.switchHold
        keyboard.hapticOn = prefs.haptic
        keyboard.spaceLabel = spaceLabelFor(kana)
        keySounds.configure(prefs.soundPack, prefs.soundVolume)
        userDict.reloadIfClean()
        nextWords.reloadIfClean()
        shortcuts = prefs.shortcuts

        panel.applyTheme(t, bmp != null)
        val toolbarKey = prefs.toolbarHidden.sorted().joinToString(",") +
            (if (prefs.switchButton) "|globe" else "") +
            "|" + prefs.customTools.sorted().joinToString(",") + "|" + prefs.customToolTexts
        if (toolbarKey != appliedToolbar) {
            appliedToolbar = toolbarKey
            fillToolbar()
            val open = currentTab
            if (open != null && toolButtons[open] == null) hidePanel()
        }
        updateToolbar()
        styleSuggestBar()
        styleChrome()
        applyOneHand()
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
            setPadding(dp(6), 0, dp(6), 0)
        }
        toolbar = bar
        fillToolbar()
        return bar
    }

    /** Isi toolbar sesuai tombol yang dipilih di pengaturan. Pil bahasa dan gerigi selalu ada. */
    private fun fillToolbar() {
        val bar = toolbar
        val hidden = prefs.toolbarHidden
        bar.removeAllViews()
        toolDividers.clear()
        toolButtons.clear()
        oneHandButton = null
        privateButton = null
        globeButton = null
        customButtons.clear()

        fun lp(weight: Float = 1f) =
            LinearLayout.LayoutParams(0, MATCH, weight).apply { setMargins(dp(2), dp(4), dp(2), dp(4)) }

        fun addIcon(icon: Icon, desc: String, onClick: () -> Unit): IconView {
            val v = IconView(this, icon).apply {
                iconSizeDp = 20f
                contentDescription = desc
                setOnClickListener { onClick() }
            }
            bar.addView(v, lp())
            return v
        }

        fun divider() {
            val d = View(this)
            toolDividers.add(d)
            bar.addView(d, LinearLayout.LayoutParams(dp(1), dp(18)).apply { setMargins(dp(3), 0, dp(3), 0) })
        }

        // kiri: pil pengganti bahasa ketik (A / あ / ア)
        kanaButton = TextView(this).apply {
            text = "A"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setOnClickListener { cycleKana() }
            setOnLongClickListener {
                convertKanaText()
                true
            }
        }
        bar.addView(kanaButton, lp(1.25f))

        // tengah: panel ekstra
        val tools = listOf(
            listOf("emoji", "Emoji"), listOf("kaomoji", "Kaomoji"),
            listOf("phrases", "Frasa"), listOf("clipboard", "Klip dan alat edit"),
            listOf("style", "Gaya teks"),
        ).zip(
            listOf(
                ExtrasPanel.Tab.EMOJI to Icon.EMOJI, ExtrasPanel.Tab.KAOMOJI to Icon.KAOMOJI,
                ExtrasPanel.Tab.PHRASES to Icon.CHAT, ExtrasPanel.Tab.CLIPBOARD to Icon.CLIPBOARD,
                ExtrasPanel.Tab.STYLE to Icon.SPARKLE,
            ),
        ).filter { it.first[0] !in hidden }
        if (tools.isNotEmpty()) divider()
        for ((keyDesc, tabIcon) in tools) {
            toolButtons[tabIcon.first] = addIcon(tabIcon.second, keyDesc[1]) { togglePanel(tabIcon.first) }
        }

        // tombol aksi cepat pilihan pengguna
        val custom = customToolbarItems()
        if (custom.isNotEmpty()) {
            divider()
            for (tool in custom) {
                val toolIcon = tool.icon
                val v: View = if (toolIcon != null) {
                    IconView(this, toolIcon).apply {
                        iconSizeDp = 20f
                        contentDescription = tool.desc
                        setOnClickListener { tool.action() }
                    }
                } else {
                    TextView(this).apply {
                        text = tool.label
                        textSize = 12f
                        typeface = Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setSingleLine()
                        ellipsize = TextUtils.TruncateAt.END
                        contentDescription = tool.desc
                        setOnClickListener { tool.action() }
                    }
                }
                bar.addView(v, lp())
                customButtons.add(v)
            }
        }

        // kanan: tampilan, privasi, pengaturan
        divider()
        if ("onehand" !in hidden) oneHandButton = addIcon(Icon.ONE_HAND, "Mode satu tangan") { toggleOneHand() }
        if ("private" !in hidden) privateButton = addIcon(Icon.LOCK, "Mode privat") { togglePrivate() }
        if (prefs.switchButton) globeButton = addIcon(Icon.GLOBE, "Ganti keyboard") { openKeyboardPicker() }
        settingsButton = addIcon(Icon.GEAR, "Pengaturan") { openSettings() }
        AppFont.apply(bar)
    }

    /** Maksimal 4 tombol aksi cepat: aksi bawaan dulu, lalu teks cepat. */
    private fun customToolbarItems(): List<CustomTool> {
        val on = prefs.customTools
        val items = ArrayList<CustomTool>()
        if ("selectall" in on) items.add(CustomTool(Icon.SELECT_ALL, "Pilih", "Pilih semua") { editAction(android.R.id.selectAll) })
        if ("copy" in on) items.add(CustomTool(Icon.COPY, "Salin", "Salin") { editAction(android.R.id.copy) })
        if ("cut" in on) items.add(CustomTool(Icon.CUT, "Potong", "Potong") { editAction(android.R.id.cut) })
        if ("paste" in on) items.add(CustomTool(Icon.PASTE, "Tempel", "Tempel") { editAction(android.R.id.paste) })
        if ("delword" in on) items.add(CustomTool(Icon.DELETE_WORD, "Hapus", "Hapus kata") { onDeleteWord() })
        if ("kanaswap" in on) items.add(CustomTool(null, "あ⇄ア", "Ubah hiragana katakana") { convertKanaText() })
        val texts = prefs.customToolTexts.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(3)
        for (t in texts) items.add(CustomTool(null, t, t) { insertText(t) })
        return items.take(4)
    }

    private fun togglePrivate() {
        privateMode = !privateMode
        if (privateMode) clips.clear()
        updateToolbar()
        updateSuggestions()
        Toast.makeText(
            this,
            if (privateMode) "Mode privat aktif: saran, belajar kata, dan riwayat clipboard dimatikan"
            else "Mode privat dimatikan",
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun updateToolbar() {
        if (!::kanaButton.isInitialized) return
        val t = prefs.theme
        val fg = if (prefs.hasBackground) Color.WHITE else t.text
        for ((tab, btn) in toolButtons) styleToolButton(btn, tab == currentTab, t, fg)
        oneHandButton?.let { styleToolButton(it, prefs.oneHand != "off", t, fg) }
        privateButton?.let { styleToolButton(it, privateMode, t, fg) }
        globeButton?.let { styleToolButton(it, false, t, fg) }
        for (b in customButtons) {
            if (b is TextView) b.setTextColor(fg)
            styleToolButton(b, false, t, fg)
        }
        styleToolButton(settingsButton, false, t, fg)
        for (d in toolDividers) d.setBackgroundColor(withAlpha(fg, 70))

        val off = kana == Kana.OFF
        kanaButton.text = when (kana) {
            Kana.OFF -> "A"
            Kana.HIRAGANA -> "あ"
            Kana.KATAKANA -> "ア"
        }
        kanaButton.setTextColor(if (off) t.text else t.onAccent)
        kanaButton.background = GradientDrawable().apply {
            cornerRadius = dpF(12f)
            setColor(if (off) withAlpha(t.key, if (prefs.hasBackground) 205 else 255) else t.accent)
        }
    }

    private fun styleToolButton(btn: View, active: Boolean, t: KeyTheme, fg: Int) {
        val color = if (active) t.onAccent else fg
        if (btn is IconView) btn.tint = color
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

    /** Garis tipis di bawah toolbar dan warna tombol di kolom samping. */
    private fun styleChrome() {
        if (!::barLine.isInitialized) return
        val t = prefs.theme
        val fg = if (prefs.hasBackground) Color.WHITE else t.hint
        barLine.setBackgroundColor(withAlpha(fg, if (prefs.hasBackground) 50 else 90))
        val icon = if (prefs.hasBackground) Color.WHITE else t.text
        for (b in listOf(sideExit, sideSwitch)) {
            b.tint = icon
            b.background = GradientDrawable().apply {
                cornerRadius = dpF(12f)
                setColor(withAlpha(t.key, if (prefs.hasBackground) 205 else 255))
            }
        }
    }

    // ------------------------------------------------------ mode satu tangan

    private fun buildSideColumn(): LinearLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        fun lp() = LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(0, dp(6), 0, dp(6)) }
        sideSwitch = IconView(this, Icon.ARROW_L).apply { setOnClickListener { switchOneHandSide() } }
        sideExit = IconView(this, Icon.EXPAND).apply { setOnClickListener { setOneHand("off") } }
        col.addView(sideSwitch, lp())
        col.addView(sideExit, lp())
        return col
    }

    private fun setOneHand(mode: String) {
        prefs.oneHand = mode
        if (mode != "off") prefs.oneHandLast = mode
        applyOneHand()
        updateToolbar()
    }

    private fun toggleOneHand() = setOneHand(if (prefs.oneHand == "off") prefs.oneHandLast else "off")

    private fun switchOneHandSide() = setOneHand(if (prefs.oneHand == "right") "left" else "right")

    /** Keyboard memenuhi layar, atau menyempit ke satu sisi dengan kolom tombol di sebelahnya. */
    private fun applyOneHand() {
        if (!::inner.isInitialized) return
        val mode = prefs.oneHand
        if (mode == appliedOneHand) return
        appliedOneHand = mode
        root.removeAllViews()
        val full = mode == "off"
        inner.layoutParams = LinearLayout.LayoutParams(0, WRAP, if (full) 1f else 0.8f)
        sideCol.layoutParams = LinearLayout.LayoutParams(0, MATCH, 0.2f)
        sideCol.visibility = if (full) View.GONE else View.VISIBLE
        sideSwitch.icon = if (mode == "right") Icon.ARROW_L else Icon.ARROW_R
        if (mode == "right") {
            root.addView(sideCol)
            root.addView(inner)
        } else {
            root.addView(inner)
            root.addView(sideCol)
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
        AppFont.apply(bar)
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
        if (!prefs.suggestOn || !suggestOk || currentTab != null) {
            showSuggestions(emptyList())
            return
        }
        showSuggestions(if (kana != Kana.OFF) kanaSuggestions() else wordSuggestions())
    }

    private fun wordSuggestions(): List<Pair<String, () -> Unit>> {
        val ic = currentInputConnection ?: return emptyList()
        val before = ic.getTextBeforeCursor(32, 0)?.toString() ?: return emptyList()
        val token = shortcutToken(before)
        if (token.isNotEmpty()) {
            val key = token.lowercase()
            return allShortcuts().filter { it.first.startsWith(key) }.take(3).map { (_, text) ->
                text.replace('\n', ' ') to { replaceWord(token.length, "$text ") }
            }
        }
        val word = Suggester.trailingWord(before)
        if (word.isEmpty()) return nextWordSuggestions(before)
        // urutan: kata yang biasa mengikuti kata sebelumnya, kata pribadi, lalu kamus bawaan
        val prev = if (predictOn()) previousWord(before.substring(0, before.length - word.length), before.length >= 32) else null
        val chained = if (prev != null) nextWords.predict(prev, 2, word) else emptyList()
        val mine = if (prefs.learnWords) userDict.suggest(word, 2) else emptyList()
        val base = Suggester.suggest(word, prefs.suggestLang, 3)
        val seen = HashSet<String>()
        val merged = ArrayList<String>()
        for (c in chained + mine + base) {
            if (seen.add(c.lowercase())) merged.add(c)
            if (merged.size >= 3) break
        }
        return merged.map { cand ->
            val cased = Suggester.applyCase(word, cand)
            cased to {
                if (prev != null && !noLearn) nextWords.learn(prev, cased)
                replaceWord(word.length, "$cased ")
            }
        }
    }

    private fun predictOn(): Boolean = prefs.learnWords && prefs.predictNext && !privateMode

    /** Setelah spasi: tawarkan kata yang biasa kamu ketik sesudah kata sebelumnya. */
    private fun nextWordSuggestions(before: String): List<Pair<String, () -> Unit>> {
        if (!predictOn()) return emptyList()
        val prev = previousWord(before, before.length >= 32) ?: return emptyList()
        return nextWords.predict(prev, 3).map { cand ->
            cand to {
                if (!noLearn) nextWords.learn(prev, cand)
                replaceWord(0, "$cand ")
            }
        }
    }

    /**
     * Kata utuh tepat sebelum [rest] (teks sebelum kata yang sedang diketik), kalau hanya dipisah spasi.
     * Null kalau ada tanda baca atau baris baru di antaranya (awal kalimat), atau kata itu mungkin terpotong
     * karena teks yang terbaca penuh ([windowFull]).
     */
    private fun previousWord(rest: String, windowFull: Boolean): String? {
        if (!rest.endsWith(' ')) return null
        val trimmed = rest.trimEnd(' ')
        if (trimmed.isEmpty() || !trimmed.last().isLetter()) return null
        val prev = Suggester.trailingWord(trimmed)
        if (prev.isEmpty() || prev.length > 24 || !prev.all { it.isLetter() }) return null
        if (windowFull && prev.length == trimmed.length) return null
        return prev
    }

    /** Potongan terakhir sebelum kursor kalau diawali titik koma (calon pemicu teks pintas), kalau tidak kosong. */
    private fun shortcutToken(before: String): String {
        var i = before.length
        while (i > 0 && !before[i - 1].isWhitespace()) i--
        val t = before.substring(i)
        return if (t.length >= 2 && t[0] == ';') t else ""
    }

    /** Teks pintas buatan pengguna ditambah pemicu bawaan tanggal dan jam (dihitung saat dipakai). */
    private fun allShortcuts(): List<Pair<String, String>> {
        if (!prefs.builtinShortcuts) return shortcuts
        val taken = shortcuts.map { it.first }.toSet()
        val now = Date()
        val id = Locale.forLanguageTag("id-ID")
        val builtin = listOf(
            ";tgl" to SimpleDateFormat("d MMMM yyyy", id).format(now),
            ";jam" to SimpleDateFormat("HH:mm", id).format(now),
            ";hari" to SimpleDateFormat("EEEE", id).format(now),
            ";waktu" to SimpleDateFormat("EEEE, d MMMM yyyy HH:mm", id).format(now),
        ).filter { it.first !in taken }
        return shortcuts + builtin
    }

    /** Ganti pemicu (mis. ;nim) dengan teksnya. True kalau ada yang diganti. */
    private fun tryShortcut(): Boolean {
        if (!suggestAllowed) return false
        val ic = currentInputConnection ?: return false
        val before = ic.getTextBeforeCursor(32, 0)?.toString() ?: return false
        val token = shortcutToken(before)
        if (token.isEmpty()) return false
        val hit = allShortcuts().firstOrNull { it.first == token.lowercase() } ?: return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(token.length, 0)
        ic.commitText(hit.second + " ", 1)
        ic.endBatchEdit()
        undoCorrection = token to hit.second
        return true
    }

    /** Ganti singkatan chat (yg, tdk, dgn, ...) dengan kata utuhnya. True kalau ada yang diganti. */
    private fun tryAbbrev(): Boolean {
        if (!suggestAllowed || !prefs.expandAbbrev) return false
        val ic = currentInputConnection ?: return false
        val before = ic.getTextBeforeCursor(32, 0)?.toString() ?: return false
        val word = Suggester.trailingWord(before)
        if (word.isEmpty()) return false
        // hanya kata yang berdiri sendiri, bukan bagian dari alamat, email, atau angka
        val start = before.length - word.length
        if (start > 0) {
            val c = before[start - 1]
            if (!(c.isWhitespace() || c in "([{\"“‘")) return false
        }
        val full = Abbreviations.expand(word) ?: return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText("$full ", 1)
        ic.endBatchEdit()
        undoCorrection = word to full
        return true
    }

    /** Spasi kedua dengan cepat setelah kata: spasi pertama diganti ". ". True kalau berlaku. */
    private fun tryDoubleSpace(): Boolean {
        if (!prefs.doubleSpacePeriod || !suggestAllowed) return false
        if (SystemClock.uptimeMillis() - lastSpaceAt > 500) return false
        val ic = currentInputConnection ?: return false
        if (!ic.getSelectedText(0).isNullOrEmpty()) return false
        val before = ic.getTextBeforeCursor(2, 0)?.toString() ?: return false
        if (before.length < 2 || before[1] != ' ') return false
        val c = before[0]
        if (!(c.isLetterOrDigit() || c in ")]}\"”’'")) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(1, 0)
        ic.commitText(". ", 1)
        ic.endBatchEdit()
        return true
    }

    private fun openKeyboardPicker() {
        try {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        } catch (e: Exception) {
            // pilihan keyboard tidak bisa dibuka: abaikan
        }
    }

    override fun onSwitchKeyboard() = openKeyboardPicker()

    /** Catat kata yang baru selesai diketik ke kamus pribadi (tidak di kolom password/email/URL). */
    private fun learnWord(learnPairs: Boolean = true) {
        if (!prefs.learnWords || !prefs.suggestOn || !suggestOk || kana != Kana.OFF || noLearn) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(60, 0)?.toString() ?: return
        val word = Suggester.trailingWord(before)
        if (word.isEmpty() || word.length > 24 || !word.all { it.isLetter() }) return
        if (before.length > word.length && before[before.length - word.length - 1] == ';') return
        if (learnPairs && prefs.predictNext) {
            val prev = previousWord(before.substring(0, before.length - word.length), before.length >= 60)
            if (prev != null) nextWords.learn(prev, word)
        }
        if (word.length < 3) return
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
        val isKata = kana == Kana.KATAKANA
        val out = Suggester.suggestJa(raw, isKata, 3).toMutableList()
        // sediakan opsi ubah cepat ke bentuk kana sebaliknya (hiragana <-> katakana)
        val opposite = oppositeKanaFor(raw, isKata)
        if (opposite != null && opposite !in out) {
            if (out.size >= 3) out[out.lastIndex] = opposite else out.add(opposite)
        }
        return out.map { cand -> cand to { applyJaCandidate(cand) } }
    }

    private fun oppositeKanaFor(raw: String, isKata: Boolean): String? {
        val tmp = RomajiConverter()
        val sb = StringBuilder()
        for (ch in raw) sb.append(tmp.feed(ch))
        sb.append(tmp.flush())
        val hira = sb.toString()
        if (hira.isEmpty() || hira.none { it in 'ぁ'..'ゖ' }) return null
        return if (isKata) hira else RomajiConverter.toKatakana(hira)
    }

    private fun convertKanaText() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString()
        if (!selected.isNullOrEmpty()) {
            val swapped = RomajiConverter.toggleKana(selected)
            if (swapped != selected) {
                ic.commitText(swapped, 1)
                resetKanaTracking()
                updateSuggestions()
                return
            }
        }
        if (romaji.hasPending()) flushRomaji()
        val lookback = if (kanaTextLen > 0) kanaTextLen else 24
        val before = ic.getTextBeforeCursor(lookback, 0)?.toString().orEmpty()
        val target = if (kanaTextLen > 0 && before.length >= kanaTextLen) {
            before.takeLast(kanaTextLen)
        } else {
            // ambil rangkaian kana terakhir di sebelum kursor
            var i = before.length
            while (i > 0 && isKanaChar(before[i - 1])) i--
            before.substring(i)
        }
        val swapped = RomajiConverter.toggleKana(target)
        if (target.isEmpty() || swapped == target) {
            Toast.makeText(this, "Pilih atau ketik teks kana dulu", Toast.LENGTH_SHORT).show()
            return
        }
        ic.beginBatchEdit()
        ic.deleteSurroundingText(target.length, 0)
        ic.commitText(swapped, 1)
        ic.endBatchEdit()
        if (kanaTextLen > 0) {
            kanaTextLen = swapped.length
            kana = if (kana == Kana.HIRAGANA) Kana.KATAKANA else Kana.HIRAGANA
            keyboard.spaceLabel = spaceLabelFor(kana)
            updateToolbar()
        }
        updateSuggestions()
    }

    private fun isKanaChar(c: Char): Boolean = c in 'ぁ'..'ゖ' || c in 'ァ'..'ヶ' || c == 'ー'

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
        if (before.length > word.length && before[before.length - word.length - 1] == ';') return false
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
        if (keyboard.visibility == View.VISIBLE && keyboard.height > 0) lastKbHeight = keyboard.height
        val pct = prefs.panelHeight
        if (pct < 100 && lastKbHeight > 0) {
            // panel lebih pendek dari keyboard supaya tidak menutupi layar
            val h = (lastKbHeight * pct / 100f).toInt().coerceAtLeast(dp(170))
            panel.layoutParams = FrameLayout.LayoutParams(MATCH, h)
            keyboard.visibility = View.GONE
        } else {
            panel.layoutParams = FrameLayout.LayoutParams(MATCH, MATCH)
            keyboard.visibility = View.INVISIBLE
        }
        panel.show(tab)
        panel.visibility = View.VISIBLE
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
        // apostrof memotong kata di tengah ("don" + "'t"), jadi pasangannya tidak dicatat
        if (text.length == 1 && !text[0].isLetterOrDigit()) learnWord(learnPairs = text != "'")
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
        if (kana == Kana.OFF && tryDoubleSpace()) {
            lastSpaceAt = 0L
            undoCorrection = null
            resetKanaTracking()
            updateAutoCaps()
            updateSuggestions()
            return
        }
        if (kana == Kana.OFF && tryShortcut()) {
            lastSpaceAt = 0L
            resetKanaTracking()
            updateAutoCaps()
            updateSuggestions()
            return
        }
        if (kana == Kana.OFF && tryAbbrev()) {
            lastSpaceAt = SystemClock.uptimeMillis()
            resetKanaTracking()
            updateAutoCaps()
            updateSuggestions()
            return
        }
        val corrected = kana == Kana.OFF && suggestOk && prefs.autocorrect && tryAutocorrect()
        if (!corrected) {
            undoCorrection = null
            learnWord()
        }
        currentInputConnection?.commitText(" ", 1)
        lastSpaceAt = SystemClock.uptimeMillis()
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

    private fun metaOf(ctrl: Boolean, alt: Boolean): Int {
        var meta = 0
        if (ctrl) meta = meta or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        if (alt) meta = meta or KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        return meta
    }

    private fun sendKey(code: Int, meta: Int) {
        val ic = currentInputConnection ?: return
        val now = SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, meta))
    }

    override fun onKey(keyCode: Int, ctrl: Boolean, alt: Boolean) {
        flushRomaji()
        resetKanaTracking()
        undoCorrection = null
        sendKey(keyCode, metaOf(ctrl, alt))
        updateSuggestions()
    }

    override fun onCombo(ch: Char, ctrl: Boolean, alt: Boolean) {
        flushRomaji()
        resetKanaTracking()
        undoCorrection = null
        val lower = ch.lowercaseChar()
        val code = when (lower) {
            in 'a'..'z' -> KeyEvent.KEYCODE_A + (lower - 'a')
            in '0'..'9' -> KeyEvent.KEYCODE_0 + (lower - '0')
            ' ' -> KeyEvent.KEYCODE_SPACE
            '/' -> KeyEvent.KEYCODE_SLASH
            '\\' -> KeyEvent.KEYCODE_BACKSLASH
            '-' -> KeyEvent.KEYCODE_MINUS
            '=' -> KeyEvent.KEYCODE_EQUALS
            '.' -> KeyEvent.KEYCODE_PERIOD
            ',' -> KeyEvent.KEYCODE_COMMA
            ';' -> KeyEvent.KEYCODE_SEMICOLON
            '\'' -> KeyEvent.KEYCODE_APOSTROPHE
            '[' -> KeyEvent.KEYCODE_LEFT_BRACKET
            ']' -> KeyEvent.KEYCODE_RIGHT_BRACKET
            '`' -> KeyEvent.KEYCODE_GRAVE
            else -> 0
        }
        if (code == 0) {
            // tanda yang tidak punya tombol sendiri (mis. | atau ~): kirim sebagai teks biasa
            currentInputConnection?.commitText(ch.toString(), 1)
            return
        }
        val shifted = ch.isUpperCase()
        sendKey(code, metaOf(ctrl, alt) or if (shifted) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0)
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

    /** Pilih semua, salin, potong, atau tempel pada kolom yang sedang aktif. */
    override fun editAction(id: Int) {
        flushRomaji()
        resetKanaTracking()
        undoCorrection = null
        currentInputConnection?.performContextMenuAction(id)
        updateAutoCaps()
        updateSuggestions()
    }

    override fun clearClipboard() {
        clips.clear()
    }

    override fun customPhrases(): List<String> =
        prefs.customPhrases.lines().map { it.trim() }.filter { it.isNotEmpty() }

    override fun favKaomoji(): List<String> = prefs.favKaomoji

    override fun toggleFavKaomoji(text: String) {
        val list = prefs.favKaomoji.toMutableList()
        if (!list.remove(text)) {
            list.add(0, text)
            while (list.size > 40) list.removeAt(list.lastIndex)
        }
        prefs.favKaomoji = list
    }

    override fun customKaomoji(): List<String> =
        prefs.customKaomoji.lines().map { it.trim() }.filter { it.isNotEmpty() }

    override fun recentEmoji(): List<String> = prefs.recentEmoji

    override fun pushRecentEmoji(emoji: String) {
        if (!noLearn) prefs.pushRecentEmoji(emoji)
    }

    // --------------------------------------------------------------- helpers

    private fun captureClip() {
        if (privateMode) return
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
        if (noLearn) {
            skippedClip = text
            return
        }
        if (text == skippedClip || text in prefs.pinnedClips) return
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
