<h1 align="center">Anime Keyboard</h1>

<p align="center">
  Keyboard Android bertema anime dengan mode Jepang, emoji, kaomoji, saran kata, dan tema yang bisa diubah sesuka hati.
</p>

<p align="center">
  <a href="https://github.com/Kaaerue/AnimeKeyboard-/actions/workflows/build.yml"><img src="https://github.com/Kaaerue/AnimeKeyboard-/actions/workflows/build.yml/badge.svg" alt="Build APK"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0+">
  <img src="https://img.shields.io/badge/Kotlin-1.9-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/izin%20internet-tidak%20ada-brightgreen" alt="Tanpa izin internet">
</p>

---

## Kenapa keyboard ini

Dibuat untuk yang sering mengetik campuran Indonesia, Inggris, dan Jepang. Semua jalan offline, tanpa akun, tanpa iklan, dan tanpa library UI tambahan. Seluruh tampilannya digambar langsung dengan Canvas, jadi ringan.

## Fitur

### Mengetik
- Layout QWERTY dengan baris angka opsional, shift, caps lock, dan hapus yang bisa ditahan
- Huruf kapital otomatis di awal kalimat
- Halaman simbol biasa dan simbol Jepang (`、。「」『』ー〜 ♡ ★ ♪`)
- Mode **ひらがな / カタカナ**: ketik romaji, langsung jadi kana
- Saran kata bahasa Inggris dan Indonesia, plus koreksi otomatis yang bisa dimatikan. Kalau salah koreksi, tekan backspace sekali untuk membatalkan
- Di mode kana, muncul saran kanji dari kamus kecil bawaan, misalnya `arigatou` jadi 有難う

### Panel ekstra
- **Emoji** per kategori, lengkap dengan riwayat terbaru. Emoji yang tidak didukung perangkat disaring otomatis
- **Kaomoji** dalam 7 kategori
- **Frasa anime**, dan kamu bisa menambah frasa sendiri
- **Riwayat clipboard**, 20 salinan terakhir
- **Gaya teks**: Fullwidth, Small caps, Script, Bubble, Monospace, UwU speak, dan Sparkle

### Tampilan dan suara
- 5 tema bawaan: Sakura, Midnight Tokyo, Fontaine, Matcha, dan Akiba Neon
- Tema kustom dengan color picker dan pratinjau langsung
- Gambar latar dari galeri sendiri, kecerahannya bisa diatur
- Suara tombol: Pon, Lonceng, Koto, Klik, atau suara sistem
- Getar, efek pop, dan tinggi tombol bisa disesuaikan

## Pasang

1. Unduh APK dari bagian [Unduh](#unduh), lalu instal. Kalau diminta, izinkan instal dari sumber tidak dikenal.
2. Buka aplikasi **Anime Keyboard**.
3. Tekan **Aktifkan keyboard**, lalu nyalakan Anime Keyboard di daftar.
4. Tekan **Pilih Anime Keyboard** dan pilih di dialog yang muncul.

## Unduh

APK dibuat otomatis oleh GitHub Actions.

| Mau apa | Ke mana |
|---|---|
| Versi terbaru dari commit terakhir | Tab [Actions](../../actions), buka run paling atas, lalu unduh `AnimeKeyboard-apk` di bagian Artifacts |
| Versi rilis | Tab [Releases](../../releases). APK terlampir otomatis setiap ada tag `v*` |

Untuk membuat rilis baru:

```bash
git tag v1.1
git push --tags
```

## Build sendiri

Butuh JDK 17 dan Android SDK 34.

```bash
./gradlew assembleRelease   # hasil: app/build/outputs/apk/release/
```

Atau buka folder ini di Android Studio lalu jalankan.

## Struktur kode

Semua kode ada di `app/src/main/java/com/said/animekeyboard/`.

| File | Isi |
|---|---|
| `AnimeKeyboardService.kt` | Service keyboard: input, mode kana, saran kata, clipboard, toolbar |
| `KeyboardView.kt` | Keyboard yang digambar dengan Canvas: layout, sentuhan, shift |
| `ExtrasPanel.kt` | Panel emoji, kaomoji, frasa, clipboard, dan gaya teks |
| `RomajiConverter.kt` | Konversi romaji ke kana |
| `Suggester.kt` | Saran kata, koreksi, dan kanji (kamus di `res/raw/words_*.txt`) |
| `EmojiData.kt` | Daftar emoji dan penyaringan glyph |
| `KeySounds.kt` | Pembuat dan pemutar suara tombol |
| `Icons.kt` | Ikon vektor yang digambar dengan Canvas |
| `TextStyles.kt` | Pengubah gaya teks |
| `Themes.kt`, `Prefs.kt` | Tema (termasuk kustom) dan pengaturan |
| `SettingsActivity.kt` | Layar pengaturan dan editor tema |

## Privasi

- Tidak meminta izin internet, jadi tidak ada data yang keluar dari perangkat.
- Riwayat clipboard hanya ada di memori dan hilang saat keyboard dihentikan. Teks yang ditandai sensitif oleh aplikasi lain tidak disimpan.
- Saran kata tidak belajar dari ketikanmu, dan mati sendiri di kolom password, email, URL, dan terminal.
