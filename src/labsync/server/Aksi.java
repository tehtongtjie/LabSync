package labsync.server;

import labsync.jaringan.Protokol;
import labsync.jaringan.Siaran;
import labsync.model.Peminjaman;

// penghubung antara HandlerKlien dan ManajerLab
// setiap method menjalankan aksi ke ManajerLab, lalu kalau berhasil langsung menyiarkan stok terbaru
// dan kabar kejadiannya lewat UDP ke semua aplikasi
// sengaja dipisah dari HandlerKlien supaya kode TCP dan kode siaran tidak bercampur
public final class Aksi {

    // kelas ini hanya berisi method static, jadi konstruktornya dibuat private agar
    // tidak bisa dibuat objeknya
    private Aksi() {
    }

    // mengecek apakah balasan dari ManajerLab berarti berhasil, balasan yang
    // berhasil selalu diawali "OK"
    private static boolean ok(String balasan) {
        return balasan.startsWith("OK");
    }

    // menyiarkan stok terbaru dan kabar kejadian ke semua aplikasi, sekaligus
    // mencetaknya di terminal server
    private static void kabari(ManajerLab m, Siaran.Pengirim s, String jenis, String teks) {
        s.kirim(m.teksStok());
        s.kirimEvent(jenis, teks);
        System.out.println("[" + jenis + "] " + teks);
    }

    // mahasiswa meminjam barang
    public static String pinjam(ManajerLab m, Siaran.Pengirim s, String nim, String nama, String lokasi,
            String barangId) {
        String b = m.pinjam(nim, nama, lokasi, barangId);
        if (ok(b)) {
            // isi balasan: OK|id pinjaman|status|batas kembali
            String[] p = Protokol.pecah(b);
            // dua huruf pertama id barang adalah kode labnya, misalnya L1
            String barang = m.namaBarang(barangId) + " " + barangId.substring(0, 2);
            // status MENUNGGU berarti pinjam lintas lab yang masih butuh persetujuan
            // petugas
            if (p[2].equals("MENUNGGU")) {
                kabari(m, s, "MINTA",
                        nama + " minta pinjam " + barang + " untuk dipakai di " + lokasi + " (" + p[1] + ")");
            } else {
                kabari(m, s, "PINJAM", nama + " meminjam " + barang + " (" + p[1] + ")");
            }
        }
        return b;
    }

    // mahasiswa mengembalikan barang sambil memilih kondisinya, baik atau rusak
    public static String kembali(ManajerLab m, Siaran.Pengirim s, String id, String nim, String kondisi,
            String catatan) {
        // data pinjaman diambil dulu untuk mengisi teks kabar, kalau id salah p
        // bernilai null
        // tapi p hanya dipakai saat berhasil, jadi tidak akan terjadi error
        Peminjaman p = m.cari(id);
        // catatan dibersihkan dari karakter pemisah supaya format pesan dan file CSV
        // tidak rusak
        String b = m.kembalikan(id, nim, kondisi, Protokol.bersihkan(catatan));
        if (ok(b)) {
            kabari(m, s, "KEMBALI", p.getNama() + " mengembalikan " + m.namaBarang(p.getBarangId()) + " "
                    + p.getLabAsal() + ("RUSAK".equalsIgnoreCase(kondisi) ? " (dilaporkan RUSAK)" : "")
                    + ", perlu dicek");
        }
        return b;
    }

    // mahasiswa melaporkan kerusakan, biasanya untuk barang tetap seperti komputer
    public static String lapor(ManajerLab m, Siaran.Pengirim s, String nim, String nama, String barangId, String ket) {
        String b = m.lapor(nim, nama, barangId, Protokol.bersihkan(ket));
        if (ok(b))
            kabari(m, s, "LAPOR", nama + " melaporkan " + m.namaBarang(barangId) + " " + barangId.substring(0, 2)
                    + " rusak: " + Protokol.bersihkan(ket));
        return b;
    }

    // method di bawah ini hanya dipanggil HandlerKlien untuk perintah dari IP
    // petugas

    // petugas menyetujui permintaan pinjam lintas lab
    public static String setujui(ManajerLab m, Siaran.Pengirim s, String id) {
        String b = m.setujui(id);
        if (ok(b))
            kabari(m, s, "SETUJU", "Petugas menyetujui " + id + " (" + m.cari(id).getNama() + ")");
        return b;
    }

    // petugas menolak permintaan pinjam lintas lab
    public static String tolak(ManajerLab m, Siaran.Pengirim s, String id) {
        String b = m.tolak(id);
        if (ok(b))
            kabari(m, s, "TOLAK", "Petugas menolak " + id + " (" + m.cari(id).getNama() + ")");
        return b;
    }

    // petugas mencatat hasil pengecekan barang yang dikembalikan, yaitu BAIK,
    // RUSAK, atau HILANG
    public static String verifikasi(ManajerLab m, Siaran.Pengirim s, String id, String hasil) {
        String b = m.verifikasi(id, hasil);
        if (ok(b)) {
            Peminjaman p = m.cari(id);
            // jenis kabar CEK untuk hasil baik, selain itu memakai hasilnya langsung (RUSAK
            // atau HILANG)
            // kalau hasilnya bukan BAIK, teks kabar ditambah keterangan bahwa peminjamnya
            // diblokir
            kabari(m, s, hasil.equals("BAIK") ? "CEK" : hasil, "Hasil cek " + id + " " + m.namaBarang(p.getBarangId())
                    + ": " + hasil + (hasil.equals("BAIK") ? "" : ", " + p.getNama() + " diblokir"));
        }
        return b;
    }

    // petugas menandai laporan kerusakan sudah selesai, unit barangnya bisa dipakai
    // lagi
    public static String perbaiki(ManajerLab m, Siaran.Pengirim s, String idLaporan) {
        String b = m.perbaiki(idLaporan);
        if (ok(b))
            kabari(m, s, "PERBAIKI", "Laporan " + idLaporan + " selesai, barang bisa dipakai lagi");
        return b;
    }

    // petugas mencabut blokir mahasiswa setelah urusannya selesai di prodi
    public static String bebaskan(ManajerLab m, Siaran.Pengirim s, String nim) {
        String b = m.bebaskan(nim);
        if (ok(b))
            kabari(m, s, "BEBAS", "Blokir NIM " + nim + " dicabut petugas");
        return b;
    }

    // menjalankan proses penutupan lab, bisa dari tombol petugas atau otomatis saat
    // jam tutup
    public static String penutupan(ManajerLab m, Siaran.Pengirim s) {
        String file = m.prosesPenutupan();
        // status lab langsung disiarkan supaya semua aplikasi segera tahu lab tutup,
        // tanpa menunggu penjadwal 2 detik
        s.kirim(m.teksStatus());
        kabari(m, s, "TUTUP", "Lab tutup. Laporan penutupan untuk petugas: " + file);
        return Protokol.gabung("OK", file);
    }

    // membuka lagi lab yang sebelumnya ditutup petugas
    public static String bukaLab(ManajerLab m, Siaran.Pengirim s) {
        String b = m.bukaKembali();
        if (ok(b)) {
            s.kirim(m.teksStatus());
            kabari(m, s, "BUKA", "Lab dibuka lagi oleh petugas. Peminjaman bisa dilakukan kembali.");
        }
        return b;
    }
}