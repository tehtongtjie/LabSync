package labsync.jaringan;

// format pesan yang disepakati server dan semua aplikasi (AplikasiLab, PetugasApp, UjiRebutan, ArenaRebutan)
// satu pesan berupa satu baris teks, antarbagian dipisah tanda | dan isi setiap bagian dipisah tanda koma
//
// TCP (port 5100), dari aplikasi ke server:
//   DAFTAR                           -> BARANG|id,lab,kode,nama,jumlah,tersedia,kategori,maksJam,rusak|...
//   PINJAMAN|AKTIF / CEK / HARIINI   -> DATA|baris pinjaman|...
//   PINJAMAN|NIM:F1D...              -> DATA|...
//   LAPORAN                          -> DATA|id,nim,nama,barangId,namaBarang,lab,jenis,keterangan,waktu,status|...
//   BLOKIR                           -> DATA|nim,alasan,waktu|...
//   STATUS                           -> STATUS|buka(1/0)|menitMenujuTutup|jamBuka|jamTutup|alasanTutup|sesiServer
//   PETUGAS                          -> OK atau BUKAN (apakah IP ini terdaftar sebagai petugas)
//   PINJAM|nim|nama|lokasi|barangId  -> OK|id|DIPINJAM atau MENUNGGU|batas, HABIS|barangId, atau DITOLAK|alasan
//   KEMBALI|id|nim|BAIK atau RUSAK|catatan
//   LAPOR|nim|nama|barangId|keterangan
//
// khusus IP petugas (daftar di file petugas_ip.txt):
//   SETUJUI|id   TOLAK|id   VERIFIKASI|id|BAIK/RUSAK/HILANG   PERBAIKI|idLaporan
//   BEBASKAN|nim   TUTUP   BUKA
//
// urutan kolom baris pinjaman:
//   id,nim,nama,barangId,namaBarang,labAsal,lokasi,jamPinjam,batas,status,terlambat(1/0),catatan
//
// UDP multicast (230.0.0.88:6100), dari server ke PetugasApp dan AplikasiLab:
//   sesiServer~STATUS|...   sesiServer~STOK|id,tersedia,jumlah|...   sesiServer~EVENT|id|jenis|teks
public final class Protokol {

    // alasan tutup kalau petugas menekan Proses Penutupan
    // hanya lab yang tutup dengan alasan ini yang boleh dibuka lagi lewat perintah
    // BUKA
    public static final String DITUTUP_PETUGAS = "Ditutup petugas";

    public static final int PORT_TCP = 5100;
    // sisa dari versi lama yang memakai halaman web, saat ini tidak dipakai
    public static final int PORT_WEB = 8080;
    public static final int PORT_UDP = 6100;
    // alamat grup multicast, rentang 224.0.0.0 sampai 239.255.255.255 memang khusus
    // untuk multicast
    public static final String GRUP_MULTICAST = "230.0.0.88";

    public static final int MAKS_PINJAM_PER_MAHASISWA = 2;

    // kode dan nama keempat lab di prodi
    public static final String[][] LAB = {
            { "L1", "Lab 1 Sistem Cerdas dan Aplikasi" },
            { "L2", "Lab 2 Komunikasi Data dan Sistem Tertanam" },
            { "L3", "Lab 3 Sistem Informasi Enterprise" },
            { "L4", "Lab 4 Komputer Dasar" }
    };

    // kelas ini hanya berisi konstanta dan method static, jadi tidak perlu dibuat
    // objeknya
    private Protokol() {
    }

    // nama lengkap lab dari kodenya, misalnya L1 menjadi Lab 1 Sistem Cerdas dan
    // Aplikasi
    public static String namaLab(String kode) {
        for (String[] l : LAB)
            if (l[0].equals(kode))
                return l[1];
        return kode;
    }

    // mengecek apakah kode lab termasuk salah satu dari keempat lab
    public static boolean labValid(String kode) {
        for (String[] l : LAB)
            if (l[0].equals(kode))
                return true;
        return false;
    }

    // menggabungkan beberapa bagian menjadi satu pesan dengan pemisah |
    // contohnya gabung("PINJAM", nim, nama, lab, barangId) menjadi
    // PINJAM|nim|nama|lab|barangId
    public static String gabung(Object... bagian) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bagian.length; i++) {
            if (i > 0)
                sb.append('|');
            sb.append(bagian[i]);
        }
        return sb.toString();
    }

    // kebalikan dari gabung, memecah pesan berdasarkan tanda |
    // tanda | ditulis \\| karena di regex | punya arti khusus, angka -1 supaya
    // bagian kosong tetap terhitung
    public static String[] pecah(String pesan) {
        return pesan.split("\\|", -1);
    }

    // membuang karakter pemisah dari input pengguna supaya format pesan dan file
    // CSV tidak rusak
    // misalnya catatan "kabel, sobek" berubah menjadi "kabel sobek"
    public static String bersihkan(String teks) {
        if (teks == null)
            return "";
        return teks.replace("|", " ").replace(",", " ").replace("\n", " ").replace("\r", " ").trim();
    }
}