# Anime Keyboard ✧

![Build APK](https://github.com/Kaaerue/AnimeKeyboard-/actions/workflows/build.yml/badge.svg)

Keyboard Android bertema anime, ditulis dengan Kotlin murni (tanpa library UI tambahan). Mendukung mode Jepang, emoji, kaomoji, saran kata, dan tema yang bisa kamu atur sendiri.

> Minimal Android 7.0 (API 24).

## Fitur

**Mengetik**
- QWERTY dengan baris angka opsional, shift dan caps lock, hapus tahan-ulang, serta huruf kapital otomatis
- Halaman simbol biasa dan simbol Jepang (`、。「」『』ー〜 ♡ ★ ♪`)
- Mode **ひらがな / カタカナ**: ketik romaji, otomatis jadi kana
- **Saran kata** Inggris dan Indonesia, plus **koreksi otomatis** opsional (backspace langsung membatalkan)
- Di mode kana, saran **kanji** dari kamus kecil bawaan (`arigatou` → 有難う)

**Panel ekstra**
- **Emoji** dengan kategori dan riwayat terbaru (emoji yang tidak didukung perangkat disaring otomatis)
- **Kaomoji** dalam 7 kategori dan **frasa anime**, bisa ditambah frasa buatanmu sendiri
- **Riwayat clipboard** (20 terakhir, hanya di memori)
- **Gaya teks**: Fullwidth, Small caps, Script, Bubble, Monospace, UwU speak, Sparkle

**Tampilan dan suara**
- 5 tema: Sakura, Midnight Tokyo, Fontaine, Matcha, Akiba Neon
- **Tema kustom** dengan color picker dan pratinjau langsung
- Gambar latar sendiri dengan pengaturan gelap-terang
- Suara tombol bertema: Pon, Lonceng, Koto, Klik, atau suara sistem
- Getar, efek pop, dan tinggi tombol bisa diatur

## Pasang

1. Unduh APK (lihat [Unduh APK](#unduh-apk)) lalu instal. Izinkan "instal dari sumber tidak dikenal" kalau diminta.
2. Buka aplikasi **Anime Keyboard**.
3. Tekan **Aktifkan keyboard**, nyalakan Anime Keyboard di daftar.
4. Tekan **Pilih Anime Keyboard** dan pilih di dialog yang muncul.

## Unduh APK

APK dibuild otomatis oleh GitHub Actions.

- **Setiap commit**: tab [Actions](../../actions) → pilih run terbaru → **Artifacts** → `AnimeKeyboard-apk`.
- **Versi rilis**: tab [Releases](../../releases). APK dilampirkan otomatis saat kamu push tag `v*` (contoh: `git tag v1.1 && git push --tags`).

### APK release (bertanda tangan)

Secara default hasilnya **APK debug**, karena belum ada kunci penandatangan. APK debug tetap bisa dipakai sehari-hari, tapi bukan versi rilis yang sebenarnya. Untuk mendapat APK release:

1. Buat keystore (sekali saja):
   ```bash
   keytool -genkeypair -v -keystore release.jks -alias animekb \
     -keyalg RSA -keysize 2048 -validity 10000
   base64 -w0 release.jks     # macOS: base64 -i release.jks
   ```
2. Di GitHub buka **Settings → Secrets and variables → Actions → New repository secret**, lalu isi empat secret ini:

   | Secret | Isi |
   |---|---|
   | `KEYSTORE_BASE64` | output perintah `base64` di atas |
   | `KEYSTORE_PASSWORD` | password keystore |
   | `KEY_ALIAS` | `animekb` (atau alias yang kamu pilih) |
   | `KEY_PASSWORD` | password key |

3. Jalankan ulang: tab **Actions** → **Build APK** → **Run workflow**.

Simpan `release.jks` di tempat aman dan jangan di-commit (sudah masuk `.gitignore`). Kalau hilang, update tidak bisa dipasang di atas versi lama.

## Build sendiri

Butuh JDK 17 dan Android SDK 34.

```bash
./gradlew assembleDebug      # hasil: app/build/outputs/apk/debug/
```

Atau buka folder ini di Android Studio lalu Run.

## Struktur

| File | Isi |
|---|---|
| `AnimeKeyboardService.kt` | Service IME: input, mode kana, saran, clipboard, toolbar |
| `KeyboardView.kt` | Keyboard yang digambar di Canvas (layout, sentuhan, shift) |
| `ExtrasPanel.kt` | Panel emoji / kaomoji / frasa / klip / gaya |
| `RomajiConverter.kt` | Konversi romaji ke kana |
| `Suggester.kt`, `res/raw/words_*.txt` | Saran kata, koreksi, kamus kanji |
| `EmojiData.kt` | Daftar emoji dan penyaringan glyph |
| `KeySounds.kt` | Sintesis dan pemutar suara tombol |
| `Icons.kt` | Ikon vektor yang digambar di Canvas |
| `TextStyles.kt` | Transformasi gaya teks |
| `Themes.kt`, `Prefs.kt` | Tema (termasuk kustom) dan pengaturan |
| `SettingsActivity.kt` | Layar pengaturan dan editor tema |

## Privasi

- Tidak ada izin internet dan tidak ada data yang dikirim ke mana pun.
- Riwayat clipboard hanya disimpan di memori, hilang saat keyboard dihentikan, dan teks yang ditandai sensitif oleh aplikasi lain tidak disimpan.
- Saran kata tidak belajar dari ketikanmu dan nonaktif di kolom password, email, URL, dan terminal.
