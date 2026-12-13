package com.said.animekeyboard

object Data {

    val kaomoji: Map<String, List<String>> = linkedMapOf(
        "Senang" to listOf(
            "(＾▽＾)", "(◕‿◕)", "(≧▽≦)", "ヽ(•‿•)ノ", "٩(◕‿◕｡)۶", "(*^‿^*)",
            "(๑˃ᴗ˂)ﻭ", "o(≧▽≦)o", "(⌒‿⌒)", "＼(^o^)／", "☆*:.｡.o(≧▽≦)o.｡.:*☆",
        ),
        "Sedih" to listOf(
            "(；︵；)", "(╥﹏╥)", "(T_T)", "(ಥ﹏ಥ)", "(｡•́︿•̀｡)", "(´;ω;`)",
            "(つ﹏<｡)", "。･ﾟ･(ノД`)･ﾟ･。",
        ),
        "Marah" to listOf(
            "(╬ Ò﹏Ó)", "(｀Д´)", "ヽ(`Д´)ﾉ", "(ノಠ益ಠ)ノ彡┻━┻", "(╯°□°)╯︵ ┻━┻",
            "┬─┬ノ( º _ ºノ)", "(¬_¬)", "(눈_눈)",
        ),
        "Malu" to listOf(
            "(⁄ ⁄>⁄ ▽ ⁄<⁄ ⁄)", "(〃▽〃)", "(//▽//)", "(/ω＼)", "(*ﾉωﾉ)",
            "(⁄⁄>⁄ω⁄<⁄⁄)", "(〃´∀｀〃)", "(*/ω＼*)",
        ),
        "Neko" to listOf(
            "ฅ^•ﻌ•^ฅ", "(=^･ω･^=)", "(^・ω・^)", "=^._.^=", "(=｀ω´=)",
            "ଘ(੭*ˊᵕˋ)੭*", "(ↀДↀ)✧", "ミ●﹏☉ミ", "(^=◕ᴥ◕=^)",
        ),
        "Aksi" to listOf(
            "(ง •̀_•́)ง", "¯\\_(ツ)_/¯", "( ͡° ͜ʖ ͡°)", "(づ｡◕‿‿◕｡)づ", "ヾ(⌐■_■)ノ♪",
            "(っ˘ω˘ς )", "(ノ°ο°)ノ", "(☞ﾟヮﾟ)☞", "(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧", "(｡•̀ᴗ-)✧",
        ),
        "Simbol" to listOf(
            "♡", "♥", "❤", "★", "☆", "✧", "✦", "✿", "❀", "♪", "♫", "♬",
            "☁", "☾", "⚡", "✨", "🌸", "🍡", "🍙", "🍜", "⛩", "🎌", "💫", "🔥",
        ),
    )

    /** Frasa pendek yang sering dipakai di komunitas anime. */
    val phrases: List<String> = listOf(
        "Nani?!", "Baka!", "Sugoi!", "Kawaii~", "Yatta!", "Sasuga!",
        "Itadakimasu!", "Gochisousama!", "Ohayou~", "Oyasumi~", "Tadaima!", "Okaeri!",
        "Ganbatte!", "Otsukaresama!", "Daijoubu?", "Gomen ne~", "Arigatou gozaimasu",
        "Yare yare daze", "Ara ara~", "Dattebayo!", "Mou ii yo", "Uso daro?!",
        "Yamete kudasai!", "Senpai, notice me!",
    )
}
