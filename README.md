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

## Baru di 2.3.1

- **Gabung otomatis kelompok wajah** — kelompok orang sama yang terpecah kini menyatu sendiri: pass gabung-otomatis berjalan di akhir setiap pindai wajah, dan tombol **Gabungkan otomatis** di tab Wajah menyatukan kelompok lama tanpa pindai ulang. Keputusannya memakai kemiripan centroid antarkelompok plus pasangan anggota terbaik, dengan rem supaya orang berbeda tidak ikut tercampur lewat rantai penggabungan
- **Koreksi manual tetap dihormati** — dua kelompok yang sama-sama sudah diberi nama berbeda tidak pernah digabung otomatis, nama yang sudah ada dipertahankan, dan wajah yang pernah kamu keluarkan manual dari kelompok tidak disatukan kembali ke kelompok asalnya
- **Penugasan wajah baru lebih pintar** — wajah yang sangat mirip salah satu anggota kelompok tidak lagi membentuk kelompok terpecah hanya karena rata-rata kelompoknya tertarik pose lain; ambang konservatifnya tidak diturunkan membabi buta
- Jujur soal risiko: gabung otomatis tetap bisa salah menyatukan orang yang sangat mirip (mis. kembar); koreksi manual (keluarkan wajah, beri nama berbeda) tetap tersedia dan dihormati sesudahnya. Tanpa izin baru, data wajah lama tetap terbaca

## Baru di 2.3

- **Pengelompokan wajah di panel Galeri** — tab Wajah kini memindai foto dan mengelompokkannya per orang, sepenuhnya offline di perangkat: deteksi wajah BlazeFace (Google MediaPipe) + vektor identitas Intel face-reidentification-retail-0095, keduanya Apache-2.0 (atribusi di berkas `NOTICE`; model diunduh dan diverifikasi SHA-256 saat build, lalu dibundel ke APK). Pindai bertahap dari foto terbaru dengan cache per foto, progress, dan tombol batal; hasil sebagian tetap tersimpan. Kelompok bisa diberi nama, digabungkan, dan wajah yang salah kelompok bisa dikeluarkan; data wajah bisa dihapus kapan saja dari tab Wajah
- **Izin galeri** — atas persetujuan pengguna, aplikasi kini meminta izin membaca foto (`READ_MEDIA_IMAGES`, akses sebagian Android 14 didukung, `READ_EXTERNAL_STORAGE` untuk Android lama) hanya saat panel Galeri dibuka, supaya foto perangkat tampil langsung dan bisa dipindai wajahnya. Tetap **tanpa izin internet dan tanpa izin kamera**; foto tidak dikirim ke mana pun dan izin bisa dicabut dari pengaturan sistem. Tanpa izin, pemilih foto manual tahap 2.2 tetap tersedia
- **Album nyata** — tab Album menampilkan folder foto perangkat (bucket MediaStore) beserta jumlah dan sampulnya; ketuk album untuk melihat isinya di tab Foto
- **Jujur soal akurasi** — pengelompokan memakai ambang konservatif supaya orang berbeda tidak mudah tercampur, tapi hasilnya tidak setara Google Photos: foto miring, gelap, atau wajah terlalu kecil bisa meleset atau terlewat, dan ringkasan pindai menyebutkannya. Koreksi manual menutup sisanya
- APK membesar karena model wajah + runtime TensorFlow Lite dibundel (sebelumnya ±1,9 MB); hanya ABI `arm64-v8a` dan `armeabi-v7a` yang disertakan

## Baru di 2.2

- **Dua panel besar: Keyboard ⇄ Galeri** — pemilih tersegmentasi di atas aplikasi; panel terakhir yang dibuka diingat, dan navigasi bawah berganti mengikuti panelnya (Keyboard: Beranda, Tema, Keyboard, Teks, Lainnya; Galeri: Foto, Wajah, Album, Favorit). Semua pengaturan lama tetap sama
- **Tema Material 3 Expressive** — palet tonal diturunkan dari seed aksen tema keyboard aktif (primary, primary-container, secondary-container, surface, surface-container), bentuk bermorf dari kotak membulat 12 ke pil saat terpilih/ditekan, spring ringan untuk bentuk dan posisi, switch dan FAB mengikuti ukuran M3; animasi morph mati sendiri bila animasi sistem dimatikan
- **Panel Galeri tahap awal** — pilih foto lewat pemilih foto sistem (boleh banyak sekaligus) tanpa izin galeri atau internet baru; hanya URI foto pilihanmu yang disimpan lokal, file aslinya tidak disalin. Ketuk foto untuk melihat lebih besar, tahan lama untuk menandai favorit atau melepasnya dari galeri aplikasi (file asli tidak terhapus), dan ada filter Semua/Favorit
- **Wajah dan Album menyusul** — tab Wajah dan Album di tahap ini masih keadaan kosong yang jujur: pengelompokan foto per wajah (offline, di perangkat) dan album adalah tahap berikutnya, belum ada deteksi wajah di versi ini

## Baru di 2.1.1

- **Beranda jadi dashboard**: banner kini menampilkan status keyboard, tema aktif, versi, dan keterangan offline sebagai chip, plus pratinjau keyboard langsung dan tombol aksi cepat ke tab Tema, Keyboard, dan Teks
- **Sistem desain konsisten**: satu skala radius, spasi, dan elevasi untuk kartu, tombol, chip, kolom isian, dan dialog; dekorasi banner dibuat lebih tenang supaya isi mudah dipindai, identitas sakura/bintang/kana tetap ada
- **Interaksi lebih halus**: transisi antar-tab memudar-naik, ripple terpotong mengikuti sudut membulat, kolom isian berbingkai aksen saat fokus, pencarian punya ikon dan tombol hapus, bagian yang dilipat membuka dengan animasi
- **Lebih nyaman disentuh dan dibaca**: target sentuh chip, tema, slider, dan tombol hapus minimal 48dp, label aksesibilitas (contentDescription) di switch, slider, chip, dan tab, serta keadaan kosong yang rapi untuk pencarian dan teks pintas
- Tanpa izin baru dan tanpa library tambahan; semua pengaturan dan fitur lama tetap sama

## Baru di 2.1

- **Ikon dipoles**: ikon toolbar (emoji, kaomoji, frasa, klip, gaya teks, satu tangan, privat, bola dunia, gerigi) dan ikon navigasi pengaturan digambar ulang supaya konsisten, membulat, dan terbaca jelas di ukuran kecil — gerigi kini benar-benar berbentuk roda gigi, palet punya lubang jempol
- **Shortcut aksi cepat kini ikon**: Pilih semua, Salin, Potong, Tempel, dan Hapus kata tampil sebagai ikon (bukan label teks), jadi toolbar lebih ringkas dan seragam
- **Bayangan navigasi melayang diperbaiki**: bayangan pil navigasi bawah kini mengikuti bentuk pilnya, tidak ada lagi kesan kotak persegi di sekelilingnya

## Baru di 2.0

- **Tampilan pengaturan didesain ulang** dengan gaya anime yang lebih ekspresif, tapi tetap rapi dan tertata
- **Aksen aplikasi mengikuti tema keyboard** yang sedang aktif — ganti tema, warna banner, tombol, chip, dan navigasi ikut berubah (kontras teks tetap dijaga, termasuk tema terang seperti Kaminari dan Akiba Neon)
- **Banner gradien di tiap tab** dengan dekorasi bintang, kelopak sakura, dan glif kana
- **Navigasi bawah melayang** berbentuk pil, dengan tab aktif bergradien aksen
- **Pengaturan dikelompokkan lebih jelas**: toolbar, tombol & gestur, suara, dan mode horizontal kini terpisah; frasa & kaomoji jadi satu kelompok; catatan penjelasan tampil sebagai inset lembut dan aksi berbahaya (atur ulang, hapus kata) diberi warna peringatan

## Fitur

### Mengetik
- Layout QWERTY dengan baris angka opsional, shift, caps lock, dan hapus yang bisa ditahan
- Huruf kapital otomatis di awal kalimat
- Halaman simbol biasa dan simbol Jepang (`、。「」『』ー〜 ♡ ★ ♪`)
- Mode **ひらがな / カタカナ**: ketik romaji, langsung jadi kana. Tahan pil `A / あ / ア` (atau pakai tombol toolbar `あ⇄ア`) untuk mengubah teks kana yang dipilih atau baru diketik bolak-balik, dan baris saran ikut menampilkan opsi kana sebaliknya
- Saran kata bahasa Inggris dan Indonesia (kamus Indonesia diperluas hingga 5.400+ kata), plus koreksi otomatis yang bisa dimatikan. Kalau salah koreksi, tekan backspace sekali untuk membatalkan
- **Prediksi kata berikutnya**: setelah spasi muncul kata yang biasa kamu ketik sesudah kata itu (misalnya "terima" lalu "kasih"), dan saat mengetik awalan, kata yang cocok dengan konteks didahulukan. Dipelajari dari ketikanmu sendiri, disimpan di perangkat, bisa dimatikan dan dihapus
- **Kamus pribadi**: kata yang sering kamu ketik (nama, slang, istilah kuliah) ikut muncul di saran, paling depan. Bisa dilihat, dihapus satu per satu, atau dikosongkan dari pengaturan
- **Tekan tahan untuk karakter lain**: tahan huruf untuk aksen (à é ñ ō ...) atau tanda baca dan simbol (`Rp € £ ¥ …`), geser lalu lepas untuk memilih
- **Baris terminal**: Esc, Tab, Ctrl, Alt, `| ~ / -`, dan panah muncul otomatis di aplikasi terminal (Termux, ConnectBot, JuiceSSH, dan lainnya), atau paksa lewat pengaturan. Ctrl dan Alt bisa dikunci dengan ketuk dua kali, panah berulang kalau ditahan
- **Spasi dua kali jadi titik** dan **singkatan chat** (yg, dgn, tdk, dll. jadi kata utuh saat spasi), keduanya bisa dimatikan
- **Ganti keyboard**: tahan spasi tanpa menggeser, atau pasang tombol bola dunia di toolbar dari pengaturan
- **Tombol toolbar kustom**: pilih Pilih semua, Salin, Potong, Tempel, Hapus kata, Ubah あ⇄ア, atau teks cepat (kaomoji, salam) sebagai tombol di toolbar
- **Suara dari file sendiri**: pilih MP3, OGG, atau WAV pendek sebagai bunyi tombol
- **Aplikasi pengaturan dua panel** (Keyboard ⇄ Galeri) bertema Material 3 Expressive, navigasi bawah melayang yang berganti per panel, banner gradien tiap tab, kolom coba ketik, dan tombol atur ulang
- **Panel Galeri**: foto perangkat langsung dari MediaStore (dengan izin galeri) plus foto pilihan manual lewat pemilih foto sistem, grid thumbnail, favorit, filter Semua/Favorit, album per folder, dan pengelompokan foto per wajah yang berjalan offline di perangkat
- **Pratinjau & cari**: pratinjau keyboard langsung berubah saat tema dipilih; kolom cari di Beranda untuk lompat ke pengaturan (mis. "getar")
- **Mode horizontal**: tinggi tombol, baris angka, dan lebar keyboard bisa diatur sendiri saat HP dimiringkan
- **Gestur**: geser di spasi untuk memindahkan kursor, geser kiri di tombol hapus untuk menghapus per kata
- **Teks pintas**: ketik `;nim` lalu spasi, otomatis jadi teks panjang yang kamu atur sendiri. Ada juga pemicu bawaan `;tgl`, `;jam`, `;hari`, dan `;waktu`
- **Mode privat**: ikon gembok di toolbar mematikan saran, belajar kata, dan riwayat clipboard sementara
- **Toolbar bisa diatur**: pilih tombol mana yang tampil, dan atur tinggi panel emoji supaya tidak menutupi layar
- **Mode satu tangan**: keyboard menyempit ke kiri atau kanan, diatur lewat ikon di toolbar
- **Cadangan**: simpan dan pulihkan tema, frasa, kata pribadi, teks pintas, dan pin ke satu file
- Di mode kana, muncul saran kanji dari kamus kecil bawaan (900+ entri), misalnya `arigatou` jadi 有難う

### Panel ekstra
- **Emoji** per kategori, lengkap dengan riwayat terbaru. Emoji yang tidak didukung perangkat disaring otomatis
- **Kaomoji** dalam 7 kategori. Tahan lama kaomoji untuk menyimpannya ke **Favorit**, dan tambah kaomoji buatanmu sendiri dari pengaturan
- **Frasa anime**, dan kamu bisa menambah frasa sendiri
- **Riwayat clipboard**, 20 salinan terakhir, dengan ikon pin untuk menyematkan teks yang sering dipakai
- **Alat edit** di tab Klip: pilih semua, salin, potong, tempel
- **Gaya teks**: Fullwidth, Small caps, Script, Bubble, Monospace, UwU speak, dan Sparkle

### Tampilan dan suara
- Layar pengaturan rapi, ikut mode gelap/terang HP, dan aksennya mengikuti tema keyboard aktif, dengan pintasan untuk lompat ke bagian yang dicari
- 12 tema bawaan: Sakura, Midnight Tokyo, Fontaine, Matcha, Akiba Neon, Mizu (air), Honoo (api), Mori (hutan), Kaminari (petir), Momiji (musim gugur), Yuki (salju), dan Material You (warna dari wallpaper, ikut mode gelap/terang)
- Tema kustom dengan color picker, pratinjau langsung, dan **berbagi tema lewat kode singkat** (`AKB1:...`)
- Tema otomatis: satu tema untuk mode terang dan satu untuk mode gelap
- **Bentuk & efek tombol**: pilihan bentuk (Membulat, Kotak, Kapsul, Datar), garis tepi, jarak antar tombol, opasitas tombol, serta **efek partikel ketik ringan** (Sakura, Bintang, Percikan, Riak, Salju, Daun, atau otomatis sesuai tema)
- Gambar latar dari galeri sendiri, kecerahannya bisa diatur
- Ikon aplikasi bisa diganti: Sakura, Malam, Mono, atau Indigo
- Suara tombol: Pon, Lonceng, Koto, Klik, atau suara sistem
- Getar, efek pop, tinggi tombol, dan ukuran huruf tombol bisa disesuaikan

## Pasang

1. Unduh APK dari bagian [Unduh](#unduh), lalu instal. Kalau diminta, izinkan instal dari sumber tidak dikenal.
2. Buka aplikasi **Anime Keyboard**.
3. Tekan **Aktifkan keyboard**, lalu nyalakan Anime Keyboard di daftar.
4. Tekan **Pilih Anime Keyboard** dan pilih di dialog yang muncul.

## Unduh

APK dibuat otomatis oleh GitHub Actions.

| Mau apa | Ke mana |
|---|---|
| Versi terbaru | Tab [Releases](../../releases), rilis **Build terbaru**. File `.apk` langsung bisa diunduh dan diperbarui otomatis setiap ada commit di `main` |
| Versi bernomor | Rilis `v*` di tab Releases, dibuat saat ada tag baru |
| Artifact Actions | Tab [Actions](../../actions), tetapi GitHub selalu membungkusnya jadi `.zip`. Pakai Releases kalau mau langsung APK |

Untuk membuat rilis bernomor:

```bash
git tag v1.2
git push --tags
```

## Build sendiri

Butuh JDK 17 dan Android SDK 34.

```bash
./gradlew assembleRelease   # hasil: app/build/outputs/apk/release/
```

Atau buka folder ini di Android Studio lalu jalankan.

APK rilis ditandatangani lewat GitHub Secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD`. Build lokal tanpa kunci memakai kunci debug.

## Struktur kode

Semua kode ada di `app/src/main/java/com/said/animekeyboard/`.

| File | Isi |
|---|---|
| `AnimeKeyboardService.kt` | Service keyboard: input, mode kana, saran kata, clipboard, toolbar |
| `KeyboardView.kt` | Keyboard yang digambar dengan Canvas: layout, sentuhan, shift |
| `ExtrasPanel.kt` | Panel emoji, kaomoji, frasa, clipboard, dan gaya teks |
| `RomajiConverter.kt` | Konversi romaji ke kana |
| `Suggester.kt` | Saran kata, koreksi, dan kanji (kamus di `res/raw/words_*.txt`) |
| `Backup.kt` | Simpan dan pulihkan pengaturan ke file JSON |
| `UserDict.kt` | Kamus pribadi dari kata yang sering diketik |
| `EmojiData.kt` | Daftar emoji dan penyaringan glyph |
| `KeySounds.kt` | Pembuat dan pemutar suara tombol |
| `Icons.kt` | Ikon vektor yang digambar dengan Canvas |
| `TextStyles.kt` | Pengubah gaya teks |
| `Themes.kt`, `Prefs.kt` | Tema (termasuk kustom) dan pengaturan |
| `SettingsActivity.kt` | Layar pengaturan, status pemasangan, editor tema, dan kelola kamus pribadi |

## Privasi

- Tidak meminta izin internet, jadi tidak ada data yang keluar dari perangkat.
- Riwayat clipboard hanya ada di memori dan hilang saat keyboard dihentikan. Yang disimpan di perangkat hanya item yang kamu sematkan, sampai kamu melepasnya. Teks yang ditandai sensitif oleh aplikasi lain tidak ditangkap.
- Kamus pribadi disimpan di file lokal milik aplikasi dan tidak pernah dikirim ke mana pun. Fitur ini mati sendiri di kolom password, email, URL, dan terminal, bisa dimatikan, dan isinya bisa dihapus kapan saja.
- Panel Galeri membaca foto perangkat hanya bila kamu memberi izin galeri, dan hanya untuk ditampilkan serta dikelompokkan per wajah secara offline. File foto tidak disalin dan tidak dikirim ke mana pun; menyembunyikan/melepas foto dari galeri aplikasi tidak menghapus file aslinya, dan izin bisa dicabut kapan saja dari pengaturan sistem.
- Data wajah (kelompok orang dan vektor wajah) disimpan hanya di penyimpanan lokal aplikasi dan bisa dihapus kapan saja dari tab Wajah. Model wajahnya BlazeFace (Google MediaPipe) dan face-reidentification-retail-0095 (Intel Open Model Zoo), keduanya Apache-2.0 — lihat berkas `NOTICE`.
