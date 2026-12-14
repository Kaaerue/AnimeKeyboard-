package com.said.animekeyboard

import android.graphics.Paint

data class EmojiCategory(val icon: String, val name: String, val items: List<String>)

/**
 * Daftar emoji (hanya satu code point per emoji, tanpa ZWJ). Saat dipakai, emoji yang
 * tidak bisa digambar oleh font perangkat disaring dengan Paint.hasGlyph.
 */
object EmojiData {

    private val raw: List<Triple<String, String, String>> = listOf(
        Triple(
            "😀", "Wajah",
            """
            😀😃😄😁😆😅😂🤣😊😇🙂🙃😉😌😍🥰😘😗😙😚😋😛😝😜🤪🤨🧐🤓😎🤩🥳😏😒😞😔😟😕🙁
            😣😖😫😩🥺😢😭😤😠😡🤬🤯😳🥵🥶😱😨😰😥😓🤗🤔🤭🤫🤥😶😐😑😬🙄😯😦😧😮😲🥱😴🤤😪
            😵🤐🥴🤢🤮🤧😷🤒🤕🤑🤠😈👿👹👺🤡💩👻💀👽👾🤖🎃😺😸😹😻😼😽🙀😿😾🙈🙉🙊
            """,
        ),
        Triple(
            "👍", "Tangan",
            """
            👋🤚✋🖖👌🤏✌🤞🤟🤘🤙👈👉👆👇☝👍👎✊👊🤛🤜👏🙌👐🤲🤝🙏✍💅🤳💪👂👃👀👅👄🧠
            👶👦👧👨👩👴👵👮👷💂🕵👸🤴🎅👼🙇💁🙅🙆🙋🤦🤷💃🕺👯🚶🏃
            """,
        ),
        Triple(
            "🐱", "Alam",
            """
            🐶🐱🐭🐹🐰🦊🐻🐼🐨🐯🦁🐮🐷🐸🐵🐔🐧🐦🐤🦆🦅🦉🦇🐺🐗🐴🦄🐝🐛🦋🐌🐞🐜🐢🐍🦎🐙🦑🦐🦀
            🐡🐠🐟🐬🐳🐋🦈🐊🐅🐆🦓🦍🐘🦏🐪🐫🦒🐃🐂🐄🐎🐖🐏🐑🐐🦌🐕🐩🐈🐓🦃🕊🐇🐁🐀🐿🦔
            🌵🎄🌲🌳🌴🌱🌿☘🍀🎍🎋🍃🍂🍁🍄🌾💐🌷🌹🥀🌺🌸🌼🌻🌞🌝🌛🌜🌚🌕🌙⭐🌟✨⚡☄💥🔥🌈
            ☀⛅☁❄☃⛄💧💦🌊
            """,
        ),
        Triple(
            "🍜", "Makanan",
            """
            🍏🍎🍐🍊🍋🍌🍉🍇🍓🍈🍒🍑🍍🥥🥝🍅🍆🥑🥦🥒🌶🌽🥕🥔🍠🥐🍞🥖🧀🥚🍳🥞🥓🥩🍗🍖
            🌭🍔🍟🍕🥪🌮🌯🥗🍝🍜🍲🍛🍣🍱🥟🍤🍙🍚🍘🍥🥠🍢🍡🍧🍨🍦🥧🍰🎂🍮🍭🍬🍫🍿🍩🍪
            🥜🍯🥛🍼☕🍵🍶🍺🍻🥂🍷🥃🍸🍹🍾🥤
            """,
        ),
        Triple(
            "⚽", "Aktivitas",
            """
            ⚽🏀🏈⚾🎾🏐🏉🎱🏓🏸🥅🏒🏏⛳🏹🎣🥊🥋🎽🛹⛸🎿⛷🏂🎮🕹🎲🎯🎳🎰🧩🎨🎭🎬🎤🎧🎼🎹🥁
            🎷🎺🎸🎻📚🏆🥇🥈🥉🏅🎖🎪🎫🎟🎁🎈🎏🎀🎊🎉🎎🏮🎐
            """,
        ),
        Triple(
            "✈", "Perjalanan",
            """
            🚗🚕🚙🚌🚎🏎🚓🚑🚒🚐🚚🚛🚜🛵🏍🚲🛴🚨🚔🚍🚘🚖🚂🚃🚄🚅🚆🚇🚈🚉✈🛫🛬🚀🛸🚁⛵🚤🚢⚓
            🏠🏡🏢🏣🏥🏦🏨🏪🏫🏬🏭🏯🏰💒🗼🗽⛪🕌⛩🗾🎑🏞🌅🌄🌠🎇🎆🌇🌆🏙🌃🌌🌉🌁
            """,
        ),
        Triple(
            "💡", "Benda",
            """
            ⌚📱💻⌨🖥🖨🖱💽💾💿📷📸📹🎥📺📻⏰⏳💡🔦🕯💸💵💴💶💷💰💳💎⚖🔧🔨⚒🛠⛏🔩⚙🧱💣🔪🗡🛡
            🔮📿💈🔭🔬💊💉🧬🧪🧹🧺🚽🚿🛁🔑🗝🚪🛋🛏🧸🖼🛍✉📩📦📝📁📅📌📎✂🔒🔓
            """,
        ),
        Triple(
            "❤", "Simbol",
            """
            ❤🧡💛💚💙💜🖤🤍🤎💔❣💕💞💓💗💖💘💝💟☮✝☪🕉☸✡🔯☯♈♉♊♋♌♍♎♏♐♑♒♓🆔⚛
            🆚💮🉐㊙㊗🅰🅱🆎🆑🅾🆘❌⭕🛑⛔📛🚫💯💢♨❗❕❓❔‼⁉⚠🔱⚜🔰♻✅❇✳❎🌐💠🌀💤🆗🆙🆒🆕🆓
            ▶⏸⏯⏹⏺⏭⏮⏩⏪🔀🔁🔂🔼🔽➕➖➗✖♾💲™©®〰➰➿✔☑🔘🔴🟠🟡🟢🔵🟣⚫⚪🔺🔻🔷🔶
            """,
        ),
    )

    private val paint = Paint()

    /** Tambahkan selektor emoji (FE0F) untuk simbol satu karakter supaya tampil berwarna. */
    private fun norm(e: String): String =
        if (e.length == 1 && e[0].code in 0x203C..0x3299) e + "️" else e

    private fun split(s: String): List<String> {
        val out = ArrayList<String>()
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            i += Character.charCount(cp)
            if (cp == 0xFE0F || cp == 0x200D || Character.isWhitespace(cp)) continue
            out.add(String(Character.toChars(cp)))
        }
        return out
    }

    val categories: List<EmojiCategory> by lazy {
        raw.map { (icon, name, body) ->
            val items = split(body)
                .map { norm(it) }
                .filter { paint.hasGlyph(it) }
                .distinct()
            EmojiCategory(icon, name, items)
        }.filter { it.items.isNotEmpty() }
    }
}
