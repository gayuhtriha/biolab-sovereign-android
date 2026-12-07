# BioLab Sovereign — Native Android 120Hz Liquid Pearl Edition (POCO F6)

Repositori khusus aplikasi native Android **BioLab Sovereign (`v1.2.0-poco-f6`)** untuk ekosistem kesehatan & kecerdasan pribadi **Gayuh** (`POCO F6 24069PC21G` · Snapdragon 8s Gen 3 · 120Hz AMOLED + `Garmin Forerunner 965`).

## Arsitektur Utama & Keunggulan Native 120fps
1. **120Hz AGSL GPU Liquid Pearl Shader & Fluid Spring Physics**:
   - Mengunci layar POCO F6 ke mode refresh rate tertinggi (`120Hz`, budget frame `8,33 ms`).
   - Shader GPU native Android 13+ (`RuntimeShader` AGSL) untuk bola mutiara cair 3D volumetrik padat tanpa latar hitam dan tanpa pemotongan tepi, dilengkapi napas koherensi vagal `0,1 Hz` serta respons suara real-time.
   - Seluruh animasi kontinu (shader, partikel cuaca Purwokerto, osiloskop telemetri) berjalan di fase `DrawScope` / `graphicsLayer` dengan **0 rekomposisi Compose per frame**.
2. **5-Segmen Navigasi Tipografi Murni + Paritas Penuh Fitur Web BioLab**:
   - **Hari Ini**: Hero Liquid Pearl, **Animasi Cuaca Sistem Android 120fps (Purwokerto Live + Koreksi HR Drift FP-03)**, Cincin Langkah & Ambient Strain v2 (`Beban di Luar Olahraga`), 6 Kartu Biometrik Baseline 28H, Peta Panas Detak 24 Jam interaktif, Laci Brief Malam & Pelatih Tidur, Pita HRV 7-Malam (`lnRMSSD` & `CV%`), Kerataan Minggu & Detektor Overreaching (`FP-06`), Pola Wawasan, Simulator Keputusan 3x3 (`FP-04`), dan Unduh 3 Laporan PDF HMAC.
   - **Tren**: Grafik Bezier 120fps sentuh-geser (`7H / 14H / 28H`) dengan pita koridor Baseline 28H, Keteraturan & Hutang Tidur Eksponensial (`F02/F03`), Tren Median Bulanan (Layer 2), Rekor Sepanjang Data (Layer 3), serta Kartu Insight Olahraga Adaptif + Lembar Rincian Aktivitas Penuh (Peta Rute GPS Vektor, Split Km, & Dinamika Lari FR965).
   - **Jurnal**: Pencatat Cepat 1-Ketuk (`SI-39`), Sensor Pasif Layar Mati Android (`UsageStatsManager`), Pelacak Eksperimen Mandiri `N=1` (`FP-05`), Trajektori Klinis Lab & MCU (`FP-07`), serta Glosarium Bahasa Sehari-hari (`Arti Istilah`).
   - **Monitor**: Pemantauan langsung **Model AI 3-Cortex Aktif (`Lead`, `Critic`, `Scout`, `Edge Fallback`)**, penghitung **Token Sesi & 24 Jam** + sisa kuota TPM per provider (`provider_vault`), buku besar audit token per putaran, kesehatan **Supabase (`ap-southeast-1`)**, serta **Cloudflare Edge (`Pages`, `WSS`, `KV`, `R2 Vault`, & hitung mundur 4 jadwal `Precision Cron Worker` WIB)**.
   - **Mesin**: Radar Sains `F01–F08` on-device, status SQLite WAL lokal, Brankas Kredensial `AES-256-GCM` dengan pemicu Biometrik Sidik Jari, dan Share Sheet Intake `0,2 detik`.
3. **Full-Duplex WebSocket (`wss-3cortex-direct-v1`) & Neural Voice Barge-In**:
   - Terhubung ke `wss://tricore-nexus.pages.dev/v1/biolab-live` dengan streaming kalimat `TTS_SENTENCE` bertahap dan interupsi suara `BARGE_IN` di bawah `10 ms`.

## Siklus Improvement & Rilis APK Otomatis (CI/CD)
Setiap perubahan kode (improvement) yang di-push ke branch `main` otomatis memicu workflow `.github/workflows/build-apk.yml` yang mengompilasi dan menerbitkan **`BioLab-Sovereign-POCO-F6-latest.apk`** langsung ke halaman **GitHub Releases** repositori ini agar bisa diunduh dan dipasang dalam 1 ketukan di POCO F6.
