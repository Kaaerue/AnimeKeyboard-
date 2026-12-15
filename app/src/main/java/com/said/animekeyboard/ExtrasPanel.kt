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
        fun pinnedClips(): List<String>
        fun togglePin(text: String)
        fun clearClipboard()
        fun editAction(id: Int)
        fun customPhrases(): List<String>
        fun favKaomoji(): List<String>
        fun toggleFavKaomoji(text: String)
        fun customKaomoji(): List<String>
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
        AppFont.apply(this)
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
        AppFont.apply(content)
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
        val favList = host.favKaomoji()
        val favs = favList.toSet()
        content.addView(
            TextView(context).apply {
                text = "Tahan lama kaomoji untuk menyimpan ke favorit, tahan lagi untuk melepas."
                textSize = 12f
                setTextColor(onBgHint)
                setPadding(dp(12), dp(6), dp(12), dp(0))
            },
            LinearLayout.LayoutParams(MATCH, WRAP),
        )
        if (favList.isNotEmpty()) {
            content.addView(header("Favorit"))
            val flow = newFlow()
            favList.forEach { k -> flow.addView(kaomojiChip(k, favs)) }
            content.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        val custom = host.customKaomoji()
        if (custom.isNotEmpty()) {
            content.addView(header("Kaomoji sendiri (atur di aplikasi)"))
            val flow = newFlow()
            custom.forEach { k -> flow.addView(kaomojiChip(k, favs)) }
            content.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        for ((category, list) in Data.kaomoji) {
            content.addView(header(category))
            val flow = newFlow()
            list.forEach { k -> flow.addView(kaomojiChip(k, favs)) }
            content.addView(flow, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

    /** Ketuk untuk menyisipkan, tahan lama untuk menambah atau melepas dari favorit. */
    private fun kaomojiChip(k: String, favs: Set<String>): TextView {
        val fav = k in favs
        return chip(if (fav) "★ $k" else k, 16f) { host.insertText(k) }.apply {
            if (fav) setTextColor(theme.accent)
            setOnLongClickListener {
                host.toggleFavKaomoji(k)
                renderKeepScroll()
                true
            }
        }
    }

    /** Gambar ulang isi tab tanpa melompat ke atas, supaya posisi gulir tetap. */
    private fun renderKeepScroll() {
        val y = scroll.scrollY
        render()
        scroll.post { scroll.scrollTo(0, y) }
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

    /** Baris alat edit: pilih semua, salin, potong, tempel. */
    private fun editRow(): LinearLayout {
        val row = LinearLayout(context).apply { orientation = HORIZONTAL }
        val actions = listOf(
            "Pilih semua" to android.R.id.selectAll,
            "Salin" to android.R.id.copy,
            "Potong" to android.R.id.cut,
            "Tempel" to android.R.id.paste,
        )
        for ((label, id) in actions) {
            row.addView(
                chip(label, 13f) { host.editAction(id) },
                LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(3), 0, dp(3), 0) },
            )
        }
        row.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(dp(5), dp(6), dp(5), dp(4)) }
        return row
    }

    private fun renderClipboard() {
        val pinned = host.pinnedClips()
        val items = host.clipboardItems()
        content.addView(editRow())
        if (items.isEmpty() && pinned.isEmpty()) {
            content.addView(
                TextView(context).apply {
                    text = "Belum ada yang disalin.\nSalin teks di aplikasi lain, nanti muncul di sini.\nKetuk ikon pin untuk menyematkan."
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(onBgHint)
                    setPadding(dp(16), dp(28), dp(16), dp(16))
                },
                LinearLayout.LayoutParams(MATCH, WRAP),
            )
            return
        }
        if (pinned.isNotEmpty()) {
            content.addView(header("Disematkan"))
            for (text in pinned) content.addView(clipRow(text, true))
        }
        if (items.isNotEmpty()) {
            val top = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            top.addView(header("Terbaru"), LinearLayout.LayoutParams(0, WRAP, 1f))
            top.addView(
                chip("Hapus riwayat", 12f) {
                    host.clearClipboard()
                    render()
                },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(8), dp(4), dp(8), 0) },
            )
            content.addView(top, LinearLayout.LayoutParams(MATCH, WRAP))
            for (text in items) content.addView(clipRow(text, false))
        }
    }

    /** Satu baris clipboard: teks (ketuk untuk menempel) dan tombol pin. */
    private fun clipRow(text: String, pinned: Boolean): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val card = chip(text, 14f) { host.insertText(text) }.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }
        row.addView(card, LinearLayout.LayoutParams(0, WRAP, 1f))
        val pin = IconView(context, Icon.PIN).apply {
            tint = if (pinned) theme.accent else theme.hint
            filled = pinned
            background = chipBackground()
            setOnClickListener {
                host.togglePin(text)
                render()
            }
        }
        row.addView(pin, LinearLayout.LayoutParams(dp(44), MATCH).apply { leftMargin = dp(6) })
        row.layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(dp(8), dp(3), dp(8), dp(3)) }
        return row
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
