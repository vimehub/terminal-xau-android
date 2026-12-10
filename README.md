# Terminal XAU Android

Aplikasi Android ringan untuk membuka https://xau.gemu.dev dan menerima notifikasi lokal terjadwal (WIB):

- CPI AS 10 Desember 2026: 20.25, 20.30, 20.35, 20.45
- GDP Inggris m/m 11 Desember 2026: 13.30, 13.55, 14.00, 14.05
- Pidato FOMC Member Waller 12 Desember 2026: 01.30, 01.55, 02.00 dini hari

Keputusan buy/sell tetap dinilai dari hasil berita dan chart setelah candle M5 pertama tutup. Notifikasi bukan perintah order otomatis.

Versi 1.1 (versionCode 2).

Dibuat oleh Dedi Rohadi.

Kalender ekonomi diambil otomatis tiap hari (alarm 00.05 WIB dan setiap aplikasi dibuka) dari feed publik Forex Factory. Event USD berdampak tinggi/menengah dan GBP/EUR berdampak tinggi dijadwalkan dengan tahapan 30 menit sebelum, 5 menit sebelum, saat rilis, dan 5 menit sesudah (WIB). Bila feed gagal diakses, jadwal bawaan tetap aktif. Buka aplikasi secara berkala agar jadwal selalu segar, terutama bila HP membatasi alarm latar belakang.
