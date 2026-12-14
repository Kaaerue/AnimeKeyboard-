# Anime Keyboard ✧

Keyboard Android (Kotlin, tanpa library UI tambahan) bertema anime.

## Fitur

- **QWERTY + simbol**: baris angka opsional, tekan lama huruf baris atas untuk angka, shift (ketuk dua kali = caps lock), hapus dengan tahan-ulang, huruf kapital otomatis di awal kalimat
- **Halaman simbol Jepang**: 、。「」『』ー〜 dan simbol dekoratif
- **Mode ひらがな / カタカナ**: ketik romaji, otomatis jadi kana. Saran kanji muncul dari kamus kecil bawaan (mis. `arigatou` -> 有難う)
- **Saran kata** Inggris + Indonesia di atas keyboard (bergantian dengan toolbar saat mengetik), plus **koreksi otomatis** opsional (backspace langsung membatalkan)
- **Emoji picker** dengan kategori dan riwayat terbaru (emoji yang tidak didukung perangkat otomatis disaring)
- **Kaomoji** (7 kategori), **frasa anime** + frasa kustom buatanmu
- **Riwayat clipboard** (20 terakhir, hanya di memori)
- **Gaya teks**: Fullwidth, Small caps, Script, Bubble, Monospace, UwU speak, Sparkle
- **Suara tombol bertema** (dibuat lewat sintesis, tanpa file audio): Pon, Lonceng, Koto, Klik, atau suara sistem
- **5 tema** (Sakura, Midnight Tokyo, Fontaine, Matcha, Akiba Neon) + **tema kustom** dengan color picker dan pratinjau, + **gambar latar sendiri**
- Ikon tombol dan toolbar digambar sebagai vektor, warnanya mengikuti tema
- Getar, efek pop, tinggi tombol bisa diatur

## Build

1. Buka folder ini di Android Studio (Hedgehog atau lebih baru) lalu tunggu Gradle sync.
2. Run di HP, atau `./gradlew assembleDebug` (APK ada di `app/build/outputs/apk/debug/`).
3. Buka aplikasi **Anime Keyboard**: tekan "1. Aktifkan keyboard", lalu "2. Pilih Anime Keyboard".

Butuh JDK 17 dan Android SDK 34.

## Struktur

| File | Isi |
|---|---|
| `AnimeKeyboardService.kt` | Service IME: input, mode kana, clipboard, toolbar |
| `KeyboardView.kt` | Keyboard yang digambar di Canvas (layout, sentuhan, shift) |
| `ExtrasPanel.kt` | Panel kaomoji / frasa / klip / gaya |
| `RomajiConverter.kt` | Konversi romaji ke kana |
| `TextStyles.kt` | Transformasi gaya teks |
| `Suggester.kt` + `res/raw/words_*.txt` | Saran kata, koreksi, kamus kanji |
| `EmojiData.kt` | Daftar emoji + penyaringan glyph |
| `KeySounds.kt` | Sintesis dan pemutar suara tombol |
| `Icons.kt` | Ikon vektor (Canvas) |
| `Themes.kt`, `Prefs.kt` | Tema (termasuk kustom) dan pengaturan |
| `SettingsActivity.kt` | Layar pengaturan |

## Build otomatis dengan GitHub Actions

Workflow ada di `.github/workflows/build.yml`. Jalan setiap push ke `main`, push tag `v*`, atau manual (tab **Actions** → *Build APK* → *Run workflow*).

- **Tanpa secrets**: menghasilkan APK debug (bisa langsung diinstal).
- **Dengan secrets**: menghasilkan APK release yang sudah ditandatangani.
- **Push tag `v*`** (mis. `v1.0`): APK otomatis dilampirkan ke GitHub Release.

APK ada di tab **Actions** → run terbaru → **Artifacts** → `AnimeKeyboard-apk`.

### Menyiapkan signing key (sekali saja)

```bash
keytool -genkeypair -v -keystore release.jks -alias animekb \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks   # macOS: base64 -i release.jks
```

Lalu di GitHub: **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Isi |
|---|---|
| `KEYSTORE_BASE64` | output `base64` di atas |
| `KEYSTORE_PASSWORD` | password keystore |
| `KEY_ALIAS` | `animekb` (atau alias yang kamu pilih) |
| `KEY_PASSWORD` | password key |

Simpan `release.jks` di tempat aman (jangan di-commit; sudah masuk `.gitignore`). Kalau hilang, update APK tidak bisa dipasang di atas versi lama.
