# LabSync: Peminjaman Alat Lab Real-time dengan Anti-Rebutan Berbasis Socket TCP/UDP

Tugas besar Pemrograman Internet.

## Latar belakang

Prodi punya 4 lab (Lab 1 Sistem Cerdas dan Aplikasi, Lab 2 Komunikasi Data dan Sistem Tertanam,
Lab 3 Sistem Informasi Enterprise, Lab 4 Komputer Dasar) yang buka pukul 08.00 sampai 17.00
**tanpa petugas yang berjaga**. Lab hanya dipantau lewat CCTV dari ruang prodi di gedung lain.

Masalahnya:

1. Tidak ada yang mencatat siapa meminjam barang apa. LCD di setiap lab hanya ada satu, jadi sering jadi rebutan.
2. Barang sering dibawa ke lab lain dan tidak jelas apakah dikembalikan, rusak, atau hilang.
3. Petugas tidak tahu keadaan lab sebelum datang mengunci.

LabSync mencatat peminjaman secara real-time dari komputer di setiap lab, mengirim kabar ke petugas di prodi,
dan memastikan satu barang tidak bisa dipinjam dua orang sekaligus.

## Struktur folder

```
LabSync/
├── .vscode/            launch.json (daftar program siap jalan) + settings.json
├── README.md
├── inventaris.csv      daftar barang keempat lab
└── src/labsync/
    ├── server/         LabSyncServer, HandlerKlien, Aksi, ManajerLab, JamOperasional
    ├── jaringan/       Protokol, KlienTCP, Siaran
    ├── data/           Penyimpanan, CekHariLibur, SumberInventaris
    ├── model/          Barang, Peminjaman, Laporan
    ├── lab/            AplikasiLab   (komputer di lab)
    ├── petugas/        PetugasApp    (dashboard prodi)
    ├── demo/           UjiRebutan, ArenaRebutan (bukti sinkronisasi)
    └── ui/             komponen tampilan yang digambar sendiri dengan Java2D
```

File data lain (`peminjaman.csv`, `laporan.csv`, `blokir.csv`, `riwayat.csv`, `petugas_ip.txt`)
dibuat otomatis oleh server saat dijalankan.

## Pembagian tugas

| Anggota | Package | Modul yang diterapkan |
|---|---|---|
| **Qiqi** | `server` | Modul 3 Thread (satu thread per koneksi, thread penjadwal), Modul 4 Sinkronisasi (`ManajerLab`), Modul 5 TCP (sisi server) |
| **Majdi** | `lab`, `ui`, `demo` | Modul 3 Thread (GUI tidak hang, rebutan 30 thread), Modul 5 TCP (sisi klien), bukti Modul 4 lewat Arena Rebutan |
| **Ayu** | `petugas`, `jaringan/Siaran`, `data` | Modul 1 Stream I/O (file CSV), Modul 2 URL (cek hari libur, unduh inventaris), Modul 6 UDP multicast |
| Bersama | `model`, `jaringan/Protokol`, `jaringan/KlienTCP` | Data dan format pesan bersama |

## Kenapa TCP dan UDP

- **TCP** untuk semua transaksi (pinjam, kembali, setujui, verifikasi), karena data ini tidak boleh hilang di jalan.
- **UDP multicast** untuk siaran status lab, stok, dan kabar kejadian. Server cukup mengirim satu paket
  ke grup `230.0.0.88` dan semua komputer lab serta petugas menerimanya. Status dikirim ulang tiap 2 detik,
  jadi kalau satu paket hilang, paket berikutnya memperbaiki.

## Kebutuhan

- JDK 11 atau lebih baru
- VS Code dengan Extension Pack for Java
- Semua laptop tersambung ke jaringan yang sama (hotspot HP). Izinkan Windows Firewall untuk Java saat diminta.

## Cara demo

Buka folder **LabSync** di VS Code, tekan `Ctrl+Shift+D`, pilih program di dropdown, lalu klik ▶.

| Laptop | Yang dijalankan |
|---|---|
| Qiqi (server + petugas) | `1b. Server DEMO`, `2. Dashboard Petugas` |
| Majdi (komputer lab) | `3. Komputer Lab`, isi IP laptop Qiqi, pilih Lab 1 |
| Ayu (komputer lab) | `3. Komputer Lab`, isi IP laptop Qiqi, pilih Lab 2 |

IP laptop Qiqi tercetak di terminal saat server menyala (pakai baris Wi-Fi).
Kalau hanya dua laptop, laptop kedua menjalankan `3. Komputer Lab` dua kali (Lab 1 dan Lab 2).
Kalau hanya satu laptop, jalankan `1b`, `2`, `3a`, dan `3b`.

Alur demo:

1. **Pinjam biasa.** Lab 1 meminjam Headphone. Stok di Lab 2 dan dashboard berubah sendiri lewat siaran UDP.
2. **Pinjam lintas lab.** Lab 2 meminta Kabel HDMI dari Lab 1, petugas menyetujui dari dashboard.
3. **Batasan.** Maksimal 2 barang per mahasiswa. Komputer, keyboard, dan mouse tidak bisa dipinjam.
4. **Kembalikan rusak.** Mahasiswa melaporkan rusak, petugas menandai Rusak, mahasiswa otomatis diblokir.
5. **Race condition.** Selalu klik **Bersihkan Data Uji** setelah setiap rebutan.
   - Jalankan `1c. Server TIDAK AMAN`, lalu `4b. Arena Rebutan`. 30 mahasiswa berebut 1 LCD:
     banyak yang berhasil dan stok jadi minus.
   - Stop server, jalankan `1b. Server DEMO`, ulangi:
     hanya 1 yang berhasil karena pengecekan dan pengurangan stok di `ManajerLab.pinjam()`
     dibungkus `synchronized (this)`.
6. **Penutupan lab.** Petugas klik Proses Penutupan. Barang yang belum kembali dicatat ke
   `penutupan_<tanggal>.txt` dan peminjamnya diblokir.
7. **Data aman.** Server dimatikan lalu dinyalakan lagi, semua data kembali karena dibaca dari file.

Catatan:

- Mode demo membuat lab tutup 15 menit setelah server menyala. Kalau peminjaman ditolak karena lab tutup, nyalakan ulang server.
- Untuk mengulang dari data kosong, stop server lalu hapus `peminjaman.csv`, `laporan.csv`, `blokir.csv`, dan `riwayat.csv`.
