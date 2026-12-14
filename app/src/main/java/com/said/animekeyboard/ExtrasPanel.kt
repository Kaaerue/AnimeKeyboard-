package com.said.animekeyboard

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Panel pengganti keyboard: emoji, kaomoji, frasa, riwayat clipboard, dan gaya teks. */
class ExtrasPanel(context: Context, private val host: Host) : LinearLayout(context) {

    interface Host {
        fun insertText(text: String)
        fun applyStyle(style: TextStyle)
        fun onBack()
        fun onDelete()
        fun onSpace()
        fun clipboardItems(): List<String>
        fun clearClipboard()
        fun customPhrases(): List<String>
        fun recentEmoji(): List<String>
        fun pushRecentEmoji(emoji: String)
    }

    enum class Tab(val title: String) {
        EMOJI("Emoji"),
        KAOMOJI("Kaomoji"),
        PHRASES("Frasa"),
        CLIPBOARD("Klip"),
        STYLE("Gaya"),
    }

    private var theme: KeyTheme = Themes.all.first()
    private var hasBg = false
    private var tab = Tab.EMOJI
    private var emojiCat = 0
    private val tabViews = HashMap<Tab, TextView>()
    private lateinit var subScroll: HorizontalScrollView
    private lateinit var subRow: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var content: LinearLayout

    private val onBgText: Int get() = if (hasBg) Color.WHITE else theme.text
    private val onBgHint: Int get() = if (hasBg) withAlpha(Color.WHITE, 190) else theme.hint

    init {
        rebuild()
    }

    fun applyTheme(theme: KeyTheme, hasBackground: Boolean) {
        this.theme = theme
        this.hasBg = hasBackground
        rebuild()
    }

    fun show(t: Tab) {
        tab = t
        render()
    }

    // ------------------------------------------------------------ structure

    private fun rebuild() {
        removeAllViews()
        orientation = VERTICAL

        val bar = LinearLayout(context)
        bar.setPadding(dp(4), dp(3), dp(4), dp(3))
        tabViews.clear()
        for (t in Tab.values()) {
            val tv = TextView(context).apply {
                text = t.title
                gravity = Gravity.CENTER
                textSize = 13f
                maxLines = 1
                setPadding(0, dp(7), 0, dp(7))
                setOnClickListener { show(t) }
            }
            tabViews[t] = tv
            bar.addView(tv, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))

        // baris kategori emoji (hanya tampil di tab Emoji)
        subScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            visibility = GONE
        }
        subRow = LinearLayout(context).apply {
            setPadding(dp(4), 0, dp(4), dp(2))
        }
        subScroll.addView(subRow)
        addView(subScroll, LinearLayout.LayoutParams(MATCH, WRAP))

        scroll = ScrollView(context)
        content = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(0, dp(2), 0, dp(6))
        }
        scroll.addView(content, LinearLayout.LayoutParams(MATCH, WRAP))
        addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))

        addView(bottomBar(), LinearLayout.LayoutParams(MATCH, WRAP))
        render()
    }

    private fun bottomBar(): LinearLayout {
        val bar = LinearLayout(context)
        bar.setPadding(dp(4), dp(2), dp(4), dp(4))
        fun lp(weight: Float) =
            LinearLayout.LayoutParams(0, dp(42), weight).apply { setMargins(dp(3), 0, dp(3), 0) }
        bar.addView(chip("ABC", 16f) { host.onBack() }, lp(1.3f))
        bar.addView(iconChip(Icon.SPACE) { host.onSpace() }, lp(4f))
        bar.addView(iconChip(Icon.BACKSPACE) { host.onDelete() }, lp(1.3f))
        return bar
    }

    private fun styleTabs() {
        val r = dpF(16f)
        for ((t, tv) in tabViews) {
            val selected = t == tab
            tv.setTextColor(if (selected) theme.onAccent else onBgText)
            tv.background = GradientDrawable().apply {
                cornerRadius = r
                setColor(if (selected) theme.accent else Color.TRANSPARENT)
            }
        }
    }

    private fun render() {
        styleTabs()
        content.removeAllViews()
        subScroll.visibility = if (tab == Tab.EMOJI) VISIBLE else GONE
        when (tab) {
            Tab.EMOJI -> renderEmoji()
            Tab.KAOMOJI -> renderKaomoji()
            Tab.PHRASES -> renderPhrases()
            Tab.CLIPBOARD -> renderClipboard()
            Tab.STYLE -> renderStyles()
        }
        scroll.scrollTo(0, 0)
    }

    // -------------------------------------------------------------- content

    private fun emojiCategories(): List<EmojiCategory> {
        val list = ArrayList<EmojiCategory>()
        val recent = host.recentEmoji()
        if (recent.isNotEmpty()) list.add(EmojiCategory("🕘", "Terbaru", recent))
        list.addAll(EmojiData.categories)
        return list
    }

    private fun renderEmoji() {
        val cats = emojiCategories()
        if (cats.isEmpty()) return
        if (emojiCat >= cats.size) emojiCat = 0

        subRow.removeAllViews()
        val pill = dpF(14f)
        cats.forEachIndexed { i, cat ->
            val tv = TextView(context).apply {
                text = cat.icon
                textSize = 20f
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(4), dp(10), dp(4))
                if (i == emojiCat) {
                    background = GradientDrawable().apply {
                        cornerRadius = pill
                        setColor(withAlpha(theme.accent, 110))
                    }
                }
                setOnClickListener {
                    emojiCat = i
                    render()
                }
            }
            subRow.addView(tv, LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(2), 0, dp(2), 0) })
        }

        val cat = cats[emojiCat]
        content.addView(header(cat.name))
        val flow = FlowLayout(context).apply {
            setPadding(dp(4), dp(2), dp(4), dp(4))
        }
        for (e in cat.items) flow.addView(emojiCell(e))
        content.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun renderKaomoji() {
        for ((category, list) in Data.kaomoji) {
            content.addView(header(category))
            val flow = newFlow()
            list.forEach { k -> flow.addView(chip(k, 16f) { host.insertText(k) }) }
            content.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

    private fun renderPhrases() {
        val custom = host.customPhrases()
        if (custom.isNotEmpty()) {
            content.addView(header("Frasa kustom (atur di aplikasi)"))
            val flow = newFlow()
            custom.forEach { p -> flow.addView(chip(p, 15f) { host.insertText(p) }) }
            content.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        content.addView(header("Anime"))
        val flow = newFlow()
        Data.phrases.forEach { p -> flow.addView(chip(p, 15f) { host.insertText(p) }) }
        content.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun renderClipboard() {
        val items = host.clipboardItems()
        if (items.isEmpty()) {
            content.addView(
                TextView(context).apply {
                    text = "Belum ada yang disalin.\nSalin teks di aplikasi lain, nanti muncul di sini."
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(onBgHint)
                    setPadding(dp(16), dp(28), dp(16), dp(16))
                },
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            return
        }
        val clear = chip("Hapus semua", 13f) {
            host.clearClipboard()
            render()
        }
        content.addView(clear, LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(8), dp(4), dp(8), dp(4)) })
        for (text in items) {
            val card = chip(text, 14f) { host.insertText(text) }.apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
            }
            content.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(dp(8), dp(3), dp(8), dp(3)) })
        }
    }

    private fun renderStyles() {
        content.addView(
            TextView(context).apply {
                text = "Ketuk gaya untuk mengubah teks yang diseleksi, atau satu baris sebelum kursor."
                textSize = 12f
                setTextColor(onBgHint)
                setPadding(dp(12), dp(6), dp(12), dp(4))
            },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
        for (style in TextStyles.all) {
            val sample = style.transform("Kawaii desu")
            val sb = SpannableStringBuilder(sample + "\n" + style.title)
            val start = sample.length + 1
            sb.setSpan(RelativeSizeSpan(0.72f), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(ForegroundColorSpan(theme.hint), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val card = chip("", 17f) { host.applyStyle(style) }.apply {
                text = sb
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
            }
            content.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(dp(8), dp(3), dp(8), dp(3)) })
        }
    }

    // -------------------------------------------------------------- helpers

    private fun newFlow(): FlowLayout = FlowLayout(context).apply {
        hGap = dp(6)
        vGap = dp(6)
        setPadding(dp(8), dp(2), dp(8), dp(4))
    }

    private fun header(text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 12f
        setTextColor(onBgHint)
        setPadding(dp(12), dp(8), dp(12), dp(2))
    }

    private fun emojiCell(e: String): TextView = TextView(context).apply {
        text = e
        textSize = 26f
        gravity = Gravity.CENTER
        minWidth = dp(44)
        minHeight = dp(44)
        val r = dpF(10f)
        background = StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_pressed),
                GradientDrawable().apply {
                    cornerRadius = r
                    setColor(theme.keyPressed)
                },
            )
            addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
        }
        setOnClickListener {
            host.insertText(e)
            host.pushRecentEmoji(e)
        }
    }

    private fun chip(text: String, sizeSp: Float, onClick: () -> Unit): TextView =
        TextView(context).apply {
            this.text = text
            textSize = sizeSp
            gravity = Gravity.CENTER
            setTextColor(theme.text)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = chipBackground()
            setOnClickListener { onClick() }
        }

    private fun iconChip(icon: Icon, onClick: () -> Unit): IconView =
        IconView(context, icon).apply {
            tint = theme.text
            background = chipBackground()
            setOnClickListener { onClick() }
        }

    private fun chipBackground(): Drawable {
        val alpha = if (hasBg) 205 else 255
        val r = dpF(10f)
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = r
            setColor(withAlpha(color, alpha))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(theme.keyPressed))
            addState(intArrayOf(), shape(theme.key))
        }
    }
}
