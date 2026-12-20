# E-RT Digital Android APK (GitHub Actions Build)

Proyek Android wrapper native **E-RT Digital** (`https://rayanputraalmaher-sudo.github.io/E-RT-Digital/`) dengan:
- **Notifikasi pop-up latar belakang** untuk **Pengumuman**, **Pengaduan**, **Surat**, **Kegiatan**, dan **Laporan Warga** langsung dari Google Sheet (`Kode.gs`).
- **Mirror Google Maven Central** agar bebas error `429 Too Many Requests`.
- **Ikon bulat penuh transparan** langsung dari `icon-512.png` repo Anda.

## Cara Build APK di GitHub Actions
1. Buat repository baru di GitHub bernama **`e-rt-digital-apk`** (pilih *Public*).
2. Ekstrak ZIP dan upload seluruh isinya ke repo tersebut (pastikan `.github/workflows/build-apk.yml`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, dan seluruh isi `app/src/` ikut masuk).
3. Buka tab **Actions** → tunggu **`Build E-RT Digital APK`** centang hijau (±2 menit).
4. Ketuk run yang selesai → bagian **Artifacts** → download **`E-RT-Digital-APK`** → ekstrak untuk mendapat **`app-debug.apk`**.
