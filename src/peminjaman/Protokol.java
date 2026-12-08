package peminjaman;

/**
 * Kesepakatan format pesan antara server, aplikasi mahasiswa, dan aplikasi petugas.
 * Semua pesan berupa SATU baris teks. Bagian dipisah "|", isi tiap bagian dipisah ",".
 *
 * TCP (port 5100), client -> server:
 *   DAFTAR                      -> ALAT|PRJ,Proyektor Epson,2,3|HDMI,Kabel HDMI,5,5|...
 *                                   (kode, nama, tersedia, total)
 *   PINJAM|nim|nama|PRJ         -> OK|PJ-0007|PRJ|17:30     (17:30 = batas kembali)
 *                               -> HABIS|PRJ
 *                               -> DITOLAK|alasan
 *   SAYA|nim                    -> DATA|PJ-0007,nim,nama,PRJ,14:30,17:30,0|...
 *   AKTIF                       -> DATA|...  (semua pinjaman yang belum kembali)
 *   KEMBALI|PJ-0007             -> OK|PJ-0007|terlambat 0 menit
 *
 *   Kolom terakhir di DATA: 1 = sudah lewat batas waktu (terlambat), 0 = belum.
 *
 * UDP multicast (grup 230.0.0.88, port 6100), server -> semua aplikasi:
 *   STOK|PRJ,2,3|HDMI,5,5|...   (dikirim tiap 2 detik dan setiap ada perubahan)
 *   EVENT|15|Rifqi meminjam Proyektor Epson   (15 = id kejadian)
 */
public final class Protokol {

    public static final int PORT_TCP = 5100;
    public static final int PORT_UDP = 6100;
    public static final String GRUP_MULTICAST = "230.0.0.88";

    public static final int MAKS_PINJAM_PER_MAHASISWA = 2;

    private Protokol() {
    }

    public static String gabung(Object... bagian) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bagian.length; i++) {
            if (i > 0) sb.append('|');
            sb.append(bagian[i]);
        }
        return sb.toString();
    }

    public static String[] pecah(String pesan) {
        return pesan.split("\\|", -1);
    }

    /** Membuang karakter pemisah dari input pengguna supaya format pesan tidak rusak. */
    public static String bersihkan(String teks) {
        return teks.replace("|", " ").replace(",", " ").trim();
    }
}
