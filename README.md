# Anime Keyboard ✧

Keyboard Android (Kotlin, tanpa library UI tambahan) bertema anime.

## Fitur

- **QWERTY + simbol**: baris angka opsional, tekan lama huruf baris atas untuk angka, shift (ketuk dua kali = caps lock), hapus dengan tahan-ulang, huruf kapital otomatis di awal kalimat
- **Halaman simbol Jepang**: 、。「」『』ー〜 dan simbol dekoratif (♡ ★ ♪ ✿ …)
- **Mode ひらがな / カタカナ**: ketik romaji, otomatis jadi kana (tombol `A` / `あ` / `ア` di toolbar)
- **Kaomoji**: 7 kategori, termasuk Neko dan Simbol
- **Frasa anime** + **frasa kustom** buatanmu sendiri
- **Riwayat clipboard** (20 terakhir, hanya di memori)
- **Gaya teks**: Fullwidth, Small caps, Script, Bubble, Monospace, UwU speak, Sparkle
- **5 tema** (Sakura, Midnight Tokyo, Fontaine, Matcha, Akiba Neon) + **gambar latar sendiri**
- Getar, suara tombol, efek pop, tinggi tombol bisa diatur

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
| `Themes.kt`, `Prefs.kt` | Tema dan pengaturan |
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
