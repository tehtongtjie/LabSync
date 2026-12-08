# Aplikasi Peminjaman Alat Lab

Proyek akhir Pemrograman Internet. Mahasiswa melihat stok alat lab (proyektor, kabel HDMI,
laptop, dan lainnya) secara langsung lalu meminjam. Petugas memantau pinjaman aktif,
mendapat peringatan keterlambatan, dan mencatat pengembalian.

Menerapkan Modul 1 sampai 6: Stream I/O, URL & URLConnection, Thread, Sinkronisasi,
Socket TCP, dan Socket UDP.

## Cara menjalankan di VS Code

1. Extract zip, lalu **File > Open Folder** dan pilih folder `AplikasiPeminjamanAlat`
   (folder yang berisi `src`, `.vscode`, dan `README.md`).
2. Tunggu ekstensi Java selesai memuat proyek (pojok kanan bawah).
3. Tekan `Ctrl+Shift+D` (Run and Debug). Pilih program di dropdown, lalu klik ▶.

| Pilihan | Fungsi |
|---|---|
| 1. Server | Server utama, **jalankan paling pertama** |
| 1b. Server (TIDAK AMAN) | Demo race condition |
| 1c. Server (demo cepat) | Batas kembali 1 menit, supaya status TERLAMBAT cepat muncul |
| 1d. Server (simulasi hari libur) | Lab tutup, peminjaman ditolak |
| 2. Petugas | Dashboard petugas lab |
| 3. Mahasiswa (login manual) | Isi NIM dan nama sendiri. Boleh dibuka beberapa kali |
| 3b. Mahasiswa contoh | Langsung masuk sebagai contoh |
| 4. Uji Rebutan | 30 mahasiswa palsu merebut alat yang stoknya 1 |

File data (`alat.csv`, `peminjaman_aktif.csv`, `riwayat_peminjaman.csv`, `sumber_alat.txt`)
dibuat otomatis di folder proyek saat server pertama kali jalan.

## Penerapan modul

| Modul | Di mana | Untuk apa |
|---|---|---|
| **1. Stream I/O** | `PenyimpananFile`, `SumberInventaris` | Membaca daftar alat dari `alat.csv`. Menyimpan pinjaman aktif ke `peminjaman_aktif.csv` dan **memulihkannya saat server dinyalakan ulang**, jadi data tidak hilang walaupun server mati. Mencatat riwayat ke `riwayat_peminjaman.csv` (mode append) |
| **2. URL & URLConnection** | `SumberInventaris`, `CekHariLibur` | Mengunduh daftar inventaris dari Google Sheets (petugas cukup mengubah spreadsheet). Mengecek hari libur nasional dari API, karena lab tutup saat libur. Kalau internet mati, memakai file cadangan |
| **3. Thread** | `PinjamServer`, `HandlerKlien`, GUI | Thread pool, satu thread per aplikasi yang terhubung. Thread penyiar yang mengirim stok tiap 2 detik dan memeriksa keterlambatan. Thread penerima UDP di aplikasi. Komunikasi GUI di thread terpisah supaya jendela tidak hang |
| **4. Sinkronisasi** | `ManajerPeminjaman` | **Inti proyek**: dua mahasiswa meminjam unit terakhir bersamaan, hanya satu yang boleh berhasil |
| **5. Socket TCP** | `HandlerKlien`, `KlienTCP` | Pinjam, kembalikan, dan lihat data. Harus pasti sampai |
| **6. Socket UDP** | `Siaran` | Siaran stok dan kabar (dipinjam, dikembalikan, terlambat) ke semua aplikasi lewat multicast |

## Race condition yang diselesaikan

Meminjam itu dua langkah, **cek lalu aksi**:
```java
if (alat.getTersedia() <= 0) return HABIS;   // 1. cek: masih ada?
alat.kurangi();                              // 2. aksi: ambil satu
```
Kalau stok tinggal 1 dan dua mahasiswa menekan "Pinjam" bersamaan, keduanya bisa lolos
pengecekan sebelum salah satu sempat mengurangi stok. Hasilnya dua orang meminjam satu unit
dan stok jadi minus.

Solusinya, seluruh langkah cek dan aksi dibungkus `synchronized (this)` di
`ManajerPeminjaman.pinjam()`, jadi hanya satu thread yang bisa berada di dalamnya.

Hasil pengujian dengan 30 mahasiswa palsu merebut terminal listrik (stok 1):

| Server | Berhasil meminjam | Stok akhir |
|---|---|---|
| Normal (synchronized) | 1 orang | 0 |
| TIDAK AMAN | 30 orang | -29 |

Data bersama lain yang juga diamankan: `peminjaman aktif` (`Collections.synchronizedMap`,
iterasi dibungkus `synchronized`), nomor ID pinjaman (`AtomicInteger`), dan socket pengirim
UDP (`synchronized kirim`).

**Kenapa tidak deadlock?** Tidak ada blok `synchronized` yang mengambil kunci kedua di
dalamnya. Deadlock butuh thread yang memegang satu kunci sambil menunggu kunci lain.

## Kenapa TCP di sini dan UDP di sana?

- **Pinjam dan kembalikan lewat TCP**: transaksi tidak boleh hilang.
- **Stok dan kabar lewat UDP multicast**: satu paket sampai ke semua aplikasi sekaligus,
  server tidak perlu tahu ada berapa aplikasi yang terbuka. Stok dikirim ulang tiap 2 detik,
  jadi kalau satu paket hilang, paket berikutnya memperbaiki.
- **Kenapa multicast, bukan broadcast?** Dengan multicast, beberapa aplikasi di laptop yang
  sama bisa mendengarkan port yang sama. Broadcast biasa hanya bisa dibuka satu aplikasi
  per port per laptop.

## Skenario demo (sekitar 8 menit)

**Persiapan:** hapus `peminjaman_aktif.csv` dan `riwayat_peminjaman.csv` supaya data bersih.
Untuk demo pakai **1c. Server (demo cepat)** supaya keterlambatan muncul dalam 1 menit.

1. **Nyalakan sistem.** Server, Petugas (di proyektor), dan 2 Mahasiswa. Tunjukkan terminal
   server: hasil unduh inventaris dan cek hari libur (Modul 2), jumlah alat, alamat IP.
2. **Pinjam.** Mahasiswa A meminjam proyektor. Tunjukkan stok di aplikasi Mahasiswa B dan
   Petugas **ikut berubah sendiri** tanpa diklik (siaran UDP). Kabar muncul di dashboard.
3. **Batasan.** Coba pinjam alat ketiga: ditolak (maksimal 2). Coba pinjam alat yang habis.
4. **Bukti sinkronisasi.** Jalankan Uji Rebutan: 1 orang berhasil. Stop server, jalankan
   **1b. TIDAK AMAN**, Uji Rebutan lagi: puluhan orang berhasil meminjam 1 unit.
5. **Keterlambatan.** Setelah 1 menit, baris di dashboard Petugas berubah merah dan muncul
   kabar TERLAMBAT. Klik "Tandai Dikembalikan".
6. **Data aman.** Stop server dengan pinjaman masih aktif, nyalakan lagi. Pinjaman muncul
   kembali karena dibaca dari `peminjaman_aktif.csv`.
7. **Sifat UDP.** Matikan server. Aplikasi tidak error, hanya menampilkan
   "Siaran UDP tidak terdeteksi".
8. **Inventaris online (opsional).** Ubah jumlah alat di Google Sheets, nyalakan ulang server,
   stok berubah.

## Menyambungkan ke Google Sheets (Modul 2)

1. Buat Google Sheets dengan kolom: `kode`, `nama`, `jumlah`, `maks_jam`. Contoh baris:
   `PRJ | Proyektor Epson | 3 | 4`.
2. **File > Share > Publish to web**, pilih sheet-nya, format **Comma-separated values (.csv)**,
   klik Publish, lalu salin link-nya.
3. Tempel link itu di baris kosong file `sumber_alat.txt` (di folder proyek), simpan.
4. Nyalakan ulang server. Terminal akan menampilkan `Inventaris diperbarui dari internet`.

## Pertanyaan yang mungkin ditanyakan dosen

**Kenapa seluruh method `pinjam` dikunci, bukan hanya `alat.kurangi()`?**
Karena yang berbahaya adalah jarak antara cek dan aksi. Kalau hanya `kurangi()` yang dikunci,
dua thread tetap bisa lolos pengecekan bersamaan.

**Kenapa server tidak mati kalau aplikasi mahasiswa ditutup paksa?**
Server memakai `BufferedReader.readLine()` yang mengembalikan `null` saat koneksi putus,
bukan `Scanner.nextLine()` yang melempar `NoSuchElementException`.

**Kenapa paket UDP yang sama bisa datang dua kali?**
Server mengirim lewat semua jaringan yang aktif (WiFi, LAN, hotspot) supaya pasti sampai.
Setiap kabar punya id, aplikasi membuang id yang sama.

**Kenapa panjang paket pakai `data.length`, bukan `pesan.length()`?**
Panjang paket dihitung dalam byte. Karakter non-ASCII butuh lebih dari 1 byte di UTF-8.

**Kalau Google Sheets atau API libur tidak bisa diakses?**
Timeout beberapa detik, lalu server memakai `alat.csv` lokal dan menganggap lab buka.

## Pembagian tugas

| Anggota | File | Modul |
|---|---|---|
| Ketua | `PinjamServer`, `HandlerKlien`, `ManajerPeminjaman`, `UjiRebutan` | 3, 4, 5 |
| Anggota 2 | `Protokol`, `KlienTCP`, `MahasiswaApp`, `PetugasApp`, `Tema` (tampilan) | 3, 5 |
| Anggota 3 | `Siaran`, `PenyimpananFile`, `SumberInventaris`, `CekHariLibur`, `Alat`, `Peminjaman` | 1, 2, 6 |

## Tips presentasi dengan 3 laptop

- Sambungkan semua laptop ke **hotspot HP**, jangan WiFi kampus.
- Kalau Windows Firewall bertanya saat program pertama kali jalan, pilih **Allow** untuk
  jaringan Private dan Public (di laptop server dan laptop client, karena client juga
  menerima siaran UDP).
- Di laptop client, ganti `localhost` di `.vscode/launch.json` dengan IP laptop server,
  atau pakai "3. Mahasiswa (login manual)" dan isi IP di dialog.
- Siapkan cadangan: semua program di satu laptop dengan `localhost`.
