package labsync.server;

import labsync.jaringan.Protokol;
import labsync.jaringan.Siaran;
import labsync.model.Peminjaman;
import labsync.model.Laporan;

/**
 * Menjalankan aksi ke ManajerLab, lalu kalau berhasil langsung mengabarkan ke
 * semua
 * aplikasi lewat siaran UDP (stok terbaru + kabar kejadian).
 * Dipisah dari HandlerKlien supaya kode jaringan dan kode siaran tidak
 * bercampur.
 */
public final class Aksi {

    private Aksi() {
    }

    private static boolean ok(String balasan) {
        return balasan.startsWith("OK");
    }

    private static void kabari(ManajerLab m, Siaran.Pengirim s, String jenis, String teks) {
        s.kirim(m.teksStok());
        s.kirimEvent(jenis, teks);
        System.out.println("[" + jenis + "] " + teks);
    }

    public static String pinjam(ManajerLab m, Siaran.Pengirim s, String nim, String nama, String lokasi,
            String barangId) {
        String b = m.pinjam(nim, nama, lokasi, barangId);
        if (ok(b)) {
            String[] p = Protokol.pecah(b);
            String barang = m.namaBarang(barangId) + " " + barangId.substring(0, 2);
            if (p[2].equals("MENUNGGU")) {
                kabari(m, s, "MINTA",
                        nama + " minta pinjam " + barang + " untuk dipakai di " + lokasi + " (" + p[1] + ")");
            } else {
                kabari(m, s, "PINJAM", nama + " meminjam " + barang + " (" + p[1] + ")");
            }
        }
        return b;
    }

    public static String kembali(ManajerLab m, Siaran.Pengirim s, String id, String nim, String kondisi,
            String catatan) {
        Peminjaman p = m.cari(id);
        String b = m.kembalikan(id, nim, kondisi, Protokol.bersihkan(catatan));
        if (ok(b)) {
            kabari(m, s, "KEMBALI", p.getNama() + " mengembalikan " + m.namaBarang(p.getBarangId()) + " "
                    + p.getLabAsal() + ("RUSAK".equalsIgnoreCase(kondisi) ? " (dilaporkan RUSAK)" : "")
                    + ", perlu dicek");
        }
        return b;
    }

    public static String lapor(ManajerLab m, Siaran.Pengirim s, String nim, String nama, String barangId, String ket) {
        String b = m.lapor(nim, nama, barangId, Protokol.bersihkan(ket));
        if (ok(b))
            kabari(m, s, "LAPOR", nama + " melaporkan " + m.namaBarang(barangId) + " " + barangId.substring(0, 2)
                    + " rusak: " + Protokol.bersihkan(ket));
        return b;
    }

    public static String setujui(ManajerLab m, Siaran.Pengirim s, String id) {
        String b = m.setujui(id);
        if (ok(b))
            kabari(m, s, "SETUJU", "Petugas menyetujui " + id + " (" + m.cari(id).getNama() + ")");
        return b;
    }

    public static String tolak(ManajerLab m, Siaran.Pengirim s, String id) {
        String b = m.tolak(id);
        if (ok(b))
            kabari(m, s, "TOLAK", "Petugas menolak " + id + " (" + m.cari(id).getNama() + ")");
        return b;
    }

    public static String verifikasi(ManajerLab m, Siaran.Pengirim s, String id, String hasil) {
        String b = m.verifikasi(id, hasil);
        if (ok(b)) {
            Peminjaman p = m.cari(id);
            kabari(m, s, hasil.equals("BAIK") ? "CEK" : hasil, "Hasil cek " + id + " " + m.namaBarang(p.getBarangId())
                    + ": " + hasil + (hasil.equals("BAIK") ? "" : ", " + p.getNama() + " diblokir"));
        }
        return b;
    }

    public static String perbaiki(ManajerLab m, Siaran.Pengirim s, String idLaporan) {
        String b = m.perbaiki(idLaporan);
        if (ok(b))
            kabari(m, s, "PERBAIKI", "Laporan " + idLaporan + " selesai, barang bisa dipakai lagi");
        return b;
    }

    public static String bebaskan(ManajerLab m, Siaran.Pengirim s, String nim) {
        String b = m.bebaskan(nim);
        if (ok(b))
            kabari(m, s, "BEBAS", "Blokir NIM " + nim + " dicabut petugas");
        return b;
    }

    public static String penutupan(ManajerLab m, Siaran.Pengirim s) {
        String file = m.prosesPenutupan();
        s.kirim(m.teksStatus()); // langsung, tanpa menunggu penjadwal 2 detik
        kabari(m, s, "TUTUP", "Lab tutup. Laporan penutupan untuk petugas: " + file);
        return Protokol.gabung("OK", file);
    }

    public static String bukaLab(ManajerLab m, Siaran.Pengirim s) {
        String b = m.bukaKembali();
        if (ok(b)) {
            s.kirim(m.teksStatus());
            kabari(m, s, "BUKA", "Lab dibuka lagi oleh petugas. Peminjaman bisa dilakukan kembali.");
        }
        return b;
    }
}