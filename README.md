# LabSync: Peminjaman Alat Lab Real-time dengan Anti-Rebutan Berbasis Socket TCP/UDP

Tugas besar Pemrograman Internet. Java Swing tanpa library tambahan (cukup JDK).

## Latar belakang

Prodi punya 4 lab: Lab 1 Sistem Cerdas dan Aplikasi, Lab 2 Komunikasi Data dan Sistem Tertanam,
Lab 3 Sistem Informasi Enterprise, dan Lab 4 Komputer Dasar. Lab buka pukul 08.00 sampai 17.00
**tanpa petugas yang berjaga**. Lab hanya dipantau lewat CCTV dari ruang prodi di gedung lain,
dan petugas datang hanya untuk membuka dan mengunci ruangan.

Masalahnya:

1. Tidak ada yang mencatat siapa meminjam barang apa (LCD proyektor, headphone, kabel HDMI).
   LCD di setiap lab hanya ada satu, jadi sering jadi rebutan.
2. Barang sering dibawa ke lab lain dan tidak jelas apakah benar dikembalikan, rusak, atau hilang.
3. Petugas di prodi tidak tahu keadaan lab sebelum datang mengunci.

## Solusi

| Program | Dijalankan di | Fungsi |
|---|---|---|
| **LabSyncServer** | 1 laptop khusus server (ruang prodi) | Pusat data dan aturan |
| **PetugasApp** | Komputer petugas di ruang prodi | Menyetujui pinjam lintas lab, mengecek pengembalian, menangani laporan, mencabut blokir |
| **AplikasiLab** | Komputer di setiap lab | Mahasiswa meminjam, mengembalikan, dan melapor kerusakan. Hanya bisa dari komputer lab, bukan HP pribadi |
| **UjiRebutan** | Alat demo (terminal) | 30 mahasiswa palsu berebut 1 barang bersamaan |
| **ArenaRebutan** | Alat demo (visual), laptop petugas | Sama seperti UjiRebutan, tapi setiap mahasiswa tampil sebagai kotak berwarna |

## Aturan

- Pinjam barang **dari lab tempat komputer itu berada** langsung berhasil.
- Pinjam barang **dari lab lain** harus **disetujui petugas** dulu.
- Maksimal **2 barang** per mahasiswa.
- Komputer, keyboard, dan mouse **tidak bisa dipinjam**, hanya bisa dilaporkan rusak.
- Semua barang **wajib kembali sebelum lab tutup**. Ada pengingat 30 dan 10 menit sebelum tutup.
- Saat mengembalikan, mahasiswa memilih kondisi barang (**baik** atau **rusak**).
  Petugas lalu mengecek lewat CCTV atau saat mengunci lab.
- **Tidak kembali sampai lab tutup, rusak, atau hilang** membuat mahasiswa **diblokir**
  sampai urusannya selesai di prodi.
- Jam 17.00 server otomatis membuat **laporan penutupan** per lab untuk petugas yang mengunci.
- Petugas **tidak perlu login**: server hanya menerima perintah petugas dari IP yang terdaftar
  di file `petugas_ip.txt`.

## Penerapan modul

| Modul | Di mana | Untuk apa |
|---|---|---|
| **1. Stream I/O** | `data/Penyimpanan` | Baca `inventaris.csv`. Simpan dan pulihkan peminjaman, laporan, dan blokir (data tetap ada walau server mati). Riwayat (append). Laporan penutupan harian. Daftar IP petugas |
| **2. URL** | `data/CekHariLibur`, `data/SumberInventaris` | Cek hari libur nasional dari API (lab tutup). Inventaris bisa diunduh dari Google Sheets |
| **3. Thread** | `server/LabSyncServer`, semua GUI | Satu thread per aplikasi yang terhubung. Thread penjadwal (status, keterlambatan, pengingat, penutupan). Thread penerima siaran. GUI tidak hang |
| **4. Sinkronisasi** | `server/ManajerLab` | Dua mahasiswa meminjam unit terakhir bersamaan, hanya satu yang berhasil |
| **5. TCP** | `server/HandlerKlien`, `jaringan/KlienTCP` | Semua transaksi: pinjam, kembali, setujui, verifikasi, dan lainnya |
| **6. UDP** | `jaringan/Siaran` | Siaran status lab, stok, dan kabar kejadian ke semua komputer lab dan petugas |

## Struktur folder

```
LabSync/
├── .vscode/            launch.json (daftar program siap jalan) + settings.json
├── README.md
└── src/labsync/
    ├── server/         LabSyncServer, HandlerKlien, Aksi, ManajerLab, JamOperasional
    ├── jaringan/       Protokol, KlienTCP, Siaran
    ├── data/           Penyimpanan, CekHariLibur, SumberInventaris
    ├── model/          Barang, Peminjaman, Laporan
    ├── lab/            AplikasiLab              (komputer di lab)
    ├── petugas/        PetugasApp               (dashboard prodi)
    ├── demo/           UjiRebutan, ArenaRebutan (bukti sinkronisasi)
    └── ui/             komponen tampilan: Tema, Kartu, Tombol, Ikon, Lencana, Sidebar,
                        BilahAtas, Tabel, Isian, Notifikasi, KartuAngka, BatangStok,
                        Segmen, KotakKode, Logo
```

File data (`inventaris.csv`, `peminjaman.csv`, `petugas_ip.txt`, dan lainnya) dibuat otomatis
oleh server di folder **LabSync** (bukan di `src`).

| Package | Isi | Penanggung jawab |
|---|---|---|
| `server` | Server, aturan peminjaman, sinkronisasi (Modul 3, 4, 5) | Qiqi |
| `lab`, `ui`, `demo` | Aplikasi komputer lab, komponen tampilan, demo rebutan | Majdi |
| `petugas`, `jaringan/Siaran`, `data` | Dashboard petugas, siaran UDP, file, URL (Modul 1, 2, 6) | Ayu |
| `model`, `jaringan/Protokol`, `jaringan/KlienTCP` | Data dan format pesan bersama | Semua |

## Tampilan

Semua jendela memakai komponen dari package `ui` supaya seragam: latar abu muda, kartu putih
bersudut bulat, satu warna utama (indigo), dan label status berwarna (hijau = aman,
kuning = menunggu, merah = bermasalah). Semua digambar sendiri dengan Java2D, jadi tidak perlu
library tambahan seperti FlatLaf.

## Cara menjalankan

Buka folder **LabSync** di VS Code, tekan `Ctrl+Shift+D`, pilih program di dropdown, lalu klik ▶.

| Pilihan | Untuk |
|---|---|
| 1. Server (jam asli 08.00-17.00) | Pemakaian normal |
| 1b. Server DEMO | **Presentasi**: lab tutup 15 menit lagi, 1 jam pinjam = 1 menit |
| 1c. Server TIDAK AMAN | Demo race condition |
| 1d. Server simulasi hari libur | Lab tutup, peminjaman ditolak |
| 2. Dashboard Petugas | Laptop petugas |
| 3. Komputer Lab | Isi IP server dan pilih lab di dialog |
| 3a sampai 3d. Komputer Lab 1-4 (localhost) | Kalau semua di satu laptop |
| 4. Uji Rebutan | Demo race condition (teks di terminal) |
| 4b. Arena Rebutan (visual) | Demo race condition dengan kotak berwarna, di laptop petugas |

## Skenario presentasi (3 laptop)

Semua laptop tersambung ke **hotspot HP yang sama** (jangan WiFi kampus).

| Laptop | Peran | Yang dijalankan |
|---|---|---|
| **Qiqi** | Server + petugas di ruang prodi | `1b. Server DEMO`, `2. Dashboard Petugas` |
| **Majdi** | Komputer di lab | `3. Komputer Lab`, isi IP laptop Qiqi, pilih Lab 1 (boleh dibuka lagi untuk Lab 2-4) |
| **Ayu** | Komputer di lab | `3. Komputer Lab`, isi IP laptop Qiqi, pilih Lab 2 (atau lab lain) |

Persiapan:

1. Hapus `peminjaman.csv`, `laporan.csv`, `blokir.csv`, dan `riwayat.csv` di laptop Qiqi supaya data bersih.
2. Jalankan server di laptop Qiqi, catat IP yang tercetak (baris Wi-Fi).
3. Laptop Qiqi menjalankan Dashboard Petugas dengan `localhost`, jadi otomatis terdaftar sebagai petugas
   (`127.0.0.1` ada di `petugas_ip.txt`).
4. Izinkan Windows Firewall (Private dan Public) di **ketiga** laptop saat diminta.

Alur demo (sekitar 10 menit):

1. **Pinjam biasa.** Di laptop Majdi (Lab 1), masuk dengan NIM dan nama, pinjam Headphone Lab 1.
   Di laptop Ayu (Lab 2) dan dashboard petugas, stok dan aktivitas berubah sendiri (siaran UDP).
2. **Pinjam lintas lab.** Di laptop Ayu (Lab 2), pinjam Kabel HDMI dari Lab 1. Statusnya
   "Menunggu persetujuan". Di dashboard Qiqi muncul permintaan baru, klik **Setujui**.
   Di laptop Ayu muncul notifikasi disetujui.
3. **Batasan.** Di laptop Majdi, pinjam Kabel HDMI Lab 1 sebagai barang kedua, lalu coba LCD Proyektor
   sebagai barang ketiga (ditolak, maksimal 2). Komputer tidak muncul di daftar karena tidak boleh dibawa.
   LCD Lab 1 jangan dipinjam di alur ini karena dipakai untuk demo rebutan.
4. **Kembalikan rusak.** Di laptop Majdi, klik Kembalikan, pilih "Ada kerusakan", tulis catatan.
   Di dashboard, tab **Perlu Dicek**, klik **Rusak**. Mahasiswa otomatis diblokir.
   Coba pinjam lagi dari laptop Majdi dengan NIM yang sama: ditolak karena diblokir.
5. **Lapor kerusakan komputer.** Dari laptop Ayu: "PC nomor 12 tidak menyala". Muncul di tab
   **Laporan Kerusakan**.
6. **Bukti sinkronisasi.** Di laptop Qiqi jalankan **4b. Arena Rebutan**, pilih LCD Proyektor Lab 1,
   klik **Mulai Rebutan**: 1 kotak hijau dari 30. Klik **Bersihkan Data Uji**. Stop server,
   jalankan **1c. TIDAK AMAN**, ulangi: banyak kotak hijau untuk 1 LCD, stok minus.
7. **Penutupan lab.** Klik **Proses Penutupan** di dashboard (atau tunggu jam tutup demo).
   Barang yang belum kembali ditandai, peminjamnya diblokir, dan file `penutupan_<tanggal>.txt` dibuat.
8. **Data aman.** Stop server, nyalakan lagi. Semua data kembali karena dibaca dari file.

## Kenapa TCP di sini dan UDP di sana?

- **Transaksi lewat TCP**: pinjam dan kembali tidak boleh hilang di jalan.
- **Status, stok, dan kabar lewat UDP multicast**: satu paket sampai ke semua komputer lab dan petugas
  sekaligus, server tidak perlu tahu ada berapa komputer. Status dikirim ulang tiap 2 detik,
  jadi kalau satu paket hilang, paket berikutnya memperbaiki.
- Multicast dipilih (bukan broadcast) supaya beberapa Aplikasi Lab di satu laptop tetap bisa menerima siaran.

## Race condition yang dicegah

```java
if (b.tersedia() <= 0) return HABIS;   // 1. cek: masih ada?
b.tambahDipinjam();                    // 2. aksi: ambil satu
```

Kalau dua mahasiswa menekan Pinjam untuk unit terakhir bersamaan, keduanya bisa lolos pengecekan
sebelum stok dikurangi. Solusinya, seluruh langkah dibungkus `synchronized (this)` di `server/ManajerLab.pinjam()`.
Semua method lain yang mengubah data juga `synchronized` dan tidak ada yang mengambil kunci kedua,
jadi tidak mungkin deadlock.

## Pertanyaan yang mungkin ditanyakan dosen

**Kenapa petugas tidak pakai login?** Komputer petugas tetap di ruang prodi, jadi IP-nya tetap.
Server mengecek IP pengirim (`socket.getInetAddress()`) dengan daftar di `petugas_ip.txt`.
Komputer lab yang mencoba perintah petugas akan ditolak.

**Bagaimana kalau mahasiswa bohong bilang barang sudah dikembalikan?** Statusnya hanya jadi
"Dikembalikan, menunggu dicek". Petugas yang memastikan lewat CCTV atau saat mengunci lab.
Kalau barangnya tidak ada, petugas menandai Hilang dan mahasiswa diblokir.

**Kenapa mahasiswa keluar otomatis?** Komputer lab dipakai bergantian. Setelah 3 menit tanpa
aktivitas, aplikasi kembali ke layar awal supaya orang berikutnya tidak memakai akun orang lain.

**Kalau server mati?** Semua data tersimpan di file CSV dan dibaca ulang saat server menyala.
Aplikasi lab menampilkan "Siaran UDP tidak terdeteksi" tanpa error.

## Menambah IP petugas

Di laptop server, buka `petugas_ip.txt` dan tambahkan IP komputer petugas, satu IP per baris,
lalu nyalakan ulang server. IP komputer bisa dilihat dengan perintah `ipconfig` (baris IPv4 Address).
