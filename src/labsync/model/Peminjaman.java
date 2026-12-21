package labsync.model;

import labsync.jaringan.Protokol;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// data satu transaksi pinjam
// alur status yang mungkin terjadi:
//   MENUNGGU        pinjam lintas lab, masih menunggu persetujuan petugas
//   DIPINJAM        barang sedang di tangan mahasiswa
//   DIKEMBALIKAN    mahasiswa sudah menaruh kembali, menunggu dicek petugas lewat CCTV atau saat mengunci lab
//   TIDAK_KEMBALI   lab sudah tutup tetapi barang belum dikembalikan
//   SELESAI         petugas sudah memastikan barang kembali dalam kondisi baik
//   RUSAK, HILANG   hasil pengecekan petugas, mahasiswa diblokir sampai urusannya selesai
//   DITOLAK         permintaan lintas lab ditolak petugas atau batal karena lab tutup
public class Peminjaman {

    // format jam yang dipakai untuk ditampilkan di aplikasi, misalnya 14:30
    public static final DateTimeFormatter JAM = DateTimeFormatter.ofPattern("HH:mm");

    private final String id;
    private final String nim;
    private final String nama;
    // id barang, misalnya L1-LCD, dua huruf pertamanya adalah lab asal barang
    private final String barangId;
    private final String lokasi; // lab tempat barang akan dipakai
    private final LocalDateTime waktuPinjam;
    // tidak final karena batasnya dihitung ulang saat pinjam lintas lab disetujui
    private LocalDateTime batas;
    private String status;
    private String catatan;

    public Peminjaman(String id, String nim, String nama, String barangId, String lokasi,
            LocalDateTime waktuPinjam, LocalDateTime batas, String status, String catatan) {
        this.id = id;
        this.nim = nim;
        this.nama = nama;
        this.barangId = barangId;
        this.lokasi = lokasi;
        this.waktuPinjam = waktuPinjam;
        this.batas = batas;
        this.status = status;
        this.catatan = catatan;
    }

    public String getId() {
        return id;
    }

    public String getNim() {
        return nim;
    }

    public String getNama() {
        return nama;
    }

    public String getBarangId() {
        return barangId;
    }

    // lab asal diambil dari bagian id barang sebelum tanda -, misalnya L1-LCD
    // menjadi L1
    public String getLabAsal() {
        return barangId.substring(0, barangId.indexOf('-'));
    }

    public String getLokasi() {
        return lokasi;
    }

    public LocalDateTime getWaktuPinjam() {
        return waktuPinjam;
    }

    public LocalDateTime getBatas() {
        return batas;
    }

    public String getStatus() {
        return status;
    }

    public String getCatatan() {
        return catatan;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setBatas(LocalDateTime batas) {
        this.batas = batas;
    }

    // catatan dibersihkan dari karakter pemisah supaya format pesan dan file CSV
    // tidak rusak
    public void setCatatan(String catatan) {
        this.catatan = Protokol.bersihkan(catatan);
    }

    // bernilai true kalau barang dipakai di lab yang berbeda dengan lab asalnya
    public boolean lintasLab() {
        return !getLabAsal().equals(lokasi);
    }

    // pinjaman yang masih dianggap dipegang mahasiswa, dipakai untuk aturan
    // maksimal 2 barang
    // MENUNGGU ikut dihitung karena stok barangnya sudah ditahan sejak permintaan
    // dibuat
    public boolean masihAktif() {
        return status.equals("MENUNGGU") || status.equals("DIPINJAM") || status.equals("TIDAK_KEMBALI");
    }

    // pinjaman yang perlu dicek petugas, yaitu yang sudah dikembalikan atau yang
    // tidak kembali sampai lab tutup
    public boolean perluDicek() {
        return status.equals("DIKEMBALIKAN") || status.equals("TIDAK_KEMBALI");
    }

    // dianggap terlambat kalau sudah lewat batas waktu tapi belum dikembalikan,
    // atau tidak kembali sampai lab tutup
    public boolean terlambat() {
        return status.equals("TIDAK_KEMBALI") || (status.equals("DIPINJAM") && LocalDateTime.now().isAfter(batas));
    }

    // lama keterlambatan dalam menit, hasilnya 0 kalau belum lewat batas
    public long menitTerlambat() {
        return Math.max(0, Duration.between(batas, LocalDateTime.now()).toMinutes());
    }

    // bernilai true kalau barang dipinjam hari ini
    public boolean hariIni() {
        return waktuPinjam.toLocalDate().equals(LocalDateTime.now().toLocalDate());
    }

    // mengubah data menjadi satu baris teks untuk dikirim ke aplikasi lewat TCP
    // nama barang ikut dikirim supaya aplikasi tidak perlu mencarinya sendiri
    // jam hanya dikirim dalam format HH:mm, dan catatan kosong diganti tanda -
    // supaya jumlah kolom tetap
    public String keTeks(String namaBarang) {
        return String.join(",", id, nim, nama, barangId, namaBarang, getLabAsal(), lokasi,
                waktuPinjam.format(JAM), batas.format(JAM), status, terlambat() ? "1" : "0",
                catatan.isEmpty() ? "-" : catatan);
    }

    // mengubah data menjadi satu baris CSV untuk disimpan di peminjaman.csv
    // waktu disimpan lengkap dengan tanggalnya supaya bisa dibaca ulang saat server
    // menyala
    public String keCsv() {
        return String.join(",", id, nim, nama, barangId, lokasi, waktuPinjam.toString(), batas.toString(),
                status, catatan.isEmpty() ? "-" : catatan);
    }

    // kebalikan dari keCsv, membuat objek Peminjaman dari satu baris CSV
    // angka -1 pada split supaya kolom kosong di akhir baris tetap terhitung
    public static Peminjaman dariCsv(String baris) {
        String[] k = baris.split(",", -1);
        return new Peminjaman(k[0], k[1], k[2], k[3], k[4], LocalDateTime.parse(k[5]), LocalDateTime.parse(k[6]),
                k[7], k[8].equals("-") ? "" : k[8]);
    }
}