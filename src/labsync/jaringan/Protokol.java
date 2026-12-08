package labsync.jaringan;

/**
 * Kesepakatan format pesan antara server dan aplikasi Java (Petugas, Papan Lab,
 * Uji Rebutan).
 * Satu pesan = satu baris teks. Bagian dipisah "|", isi tiap bagian dipisah
 * ",".
 *
 * TCP (port 5100), aplikasi -> server:
 * DAFTAR -> BARANG|id,lab,kode,nama,jumlah,tersedia,kategori,maksJam,rusak|...
 * PINJAMAN|AKTIF / CEK / HARIINI -> DATA|baris pinjaman|...
 * PINJAMAN|NIM:F1D... -> DATA|...
 * LAPORAN ->
 * DATA|id,nim,nama,barangId,namaBarang,lab,jenis,keterangan,waktu,status|...
 * BLOKIR -> DATA|nim,alasan,waktu|...
 * STATUS ->
 * STATUS|buka(1/0)|menitMenujuTutup|jamBuka|jamTutup|alasanTutup|sesiServer
 * PETUGAS -> OK atau BUKAN (apakah IP ini terdaftar sebagai petugas)
 * PINJAM|nim|nama|lokasi|barangId -> OK|id|DIPINJAM atau MENUNGGU|batas /
 * HABIS|barangId / DITOLAK|alasan
 * KEMBALI|id|nim|BAIK atau RUSAK|catatan
 * LAPOR|nim|nama|barangId|keterangan
 *
 * Khusus IP petugas (daftar di file petugas_ip.txt):
 * SETUJUI|id TOLAK|id VERIFIKASI|id|BAIK/RUSAK/HILANG PERBAIKI|idLaporan
 * BEBASKAN|nim TUTUP BUKA
 *
 * Baris pinjaman:
 * id,nim,nama,barangId,namaBarang,labAsal,lokasi,jamPinjam,batas,status,terlambat(1/0),catatan
 *
 * UDP multicast (230.0.0.88:6100), server -> Petugas dan Papan Lab:
 * sesiServer~STATUS|... sesiServer~STOK|id,tersedia,jumlah|...
 * sesiServer~EVENT|id|jenis|teks
 *
 * HTTP (port 8080), browser mahasiswa -> server: lihat HandlerWeb.
 */
public final class Protokol {

    /**
     * Alasan tutup kalau petugas menekan Proses Penutupan. Hanya tutup jenis ini
     * yang boleh dibuka lagi (BUKA).
     */
    public static final String DITUTUP_PETUGAS = "Ditutup petugas";

    public static final int PORT_TCP = 5100;
    public static final int PORT_WEB = 8080;
    public static final int PORT_UDP = 6100;
    public static final String GRUP_MULTICAST = "230.0.0.88";

    public static final int MAKS_PINJAM_PER_MAHASISWA = 2;

    /** Kode dan nama keempat lab di prodi. */
    public static final String[][] LAB = {
            { "L1", "Lab 1 Sistem Cerdas dan Aplikasi" },
            { "L2", "Lab 2 Komunikasi Data dan Sistem Tertanam" },
            { "L3", "Lab 3 Sistem Informasi Enterprise" },
            { "L4", "Lab 4 Komputer Dasar" }
    };

    private Protokol() {
    }

    public static String namaLab(String kode) {
        for (String[] l : LAB)
            if (l[0].equals(kode))
                return l[1];
        return kode;
    }

    public static boolean labValid(String kode) {
        for (String[] l : LAB)
            if (l[0].equals(kode))
                return true;
        return false;
    }

    public static String gabung(Object... bagian) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bagian.length; i++) {
            if (i > 0)
                sb.append('|');
            sb.append(bagian[i]);
        }
        return sb.toString();
    }

    public static String[] pecah(String pesan) {
        return pesan.split("\\|", -1);
    }

    /**
     * Membuang karakter pemisah dari input pengguna supaya format pesan dan CSV
     * tidak rusak.
     */
    public static String bersihkan(String teks) {
        if (teks == null)
            return "";
        return teks.replace("|", " ").replace(",", " ").replace("\n", " ").replace("\r", " ").trim();
    }
}