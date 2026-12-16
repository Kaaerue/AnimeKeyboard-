package com.said.animekeyboard

/**
 * Singkatan chat bahasa Indonesia yang diperluas jadi kata utuh saat spasi ditekan.
 * Sengaja hanya memuat singkatan yang tidak punya arti lain: "dr" (dokter), "km" (kilometer),
 * dan "sm" tidak dimasukkan.
 */
object Abbreviations {

    private val map: Map<String, String> = mapOf(
        "yg" to "yang", "dgn" to "dengan", "dg" to "dengan", "tdk" to "tidak", "gk" to "nggak",
        "krn" to "karena", "utk" to "untuk", "sdh" to "sudah", "udh" to "sudah", "blm" to "belum",
        "jg" to "juga", "jgn" to "jangan", "sy" to "saya", "kmu" to "kamu", "lg" to "lagi",
        "trs" to "terus", "tp" to "tapi", "klo" to "kalau", "klw" to "kalau", "emg" to "emang",
        "bgt" to "banget", "hrs" to "harus", "msh" to "masih", "pdhl" to "padahal", "spt" to "seperti",
        "sbg" to "sebagai", "tsb" to "tersebut", "dll" to "dan lain-lain", "dsb" to "dan sebagainya",
        "dst" to "dan seterusnya", "gmn" to "gimana", "knp" to "kenapa", "kpn" to "kapan",
        "brp" to "berapa", "sblm" to "sebelum", "stlh" to "setelah", "skrg" to "sekarang",
        "bsk" to "besok", "kmrn" to "kemarin", "bkn" to "bukan", "dlm" to "dalam", "pd" to "pada",
        "dpt" to "dapat", "hrg" to "harga", "tlg" to "tolong", "sdg" to "sedang", "ttg" to "tentang",
        "jd" to "jadi", "kyk" to "kayak", "mgkn" to "mungkin", "tgl" to "tanggal", "bljr" to "belajar",
        "tgs" to "tugas", "gpp" to "nggak apa-apa",
    )

    /**
     * Bentuk utuh dari [word], atau null kalau bukan singkatan. Huruf pertama kapital ikut terjaga
     * ("Yg" jadi "Yang"). Tulisan kapital semua ("YG") dibiarkan karena bisa jadi singkatan lain.
     */
    fun expand(word: String): String? {
        if (word.length < 2 || word.length > 5) return null
        val lower = word.lowercase()
        val full = map[lower] ?: return null
        return when {
            word == lower -> full
            word[0].isUpperCase() && word.substring(1) == lower.substring(1) ->
                full.replaceFirstChar { it.uppercase() }
            else -> null
        }
    }
}
