package labsync.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// data satu laporan barang rusak atau hilang
// selama laporan masih BARU, satu unit barang itu dianggap tidak bisa dipakai
// petugas menandai SELESAI setelah barangnya diperbaiki atau diganti
public class Laporan {

    // format waktu yang ditampilkan di tabel laporan, misalnya 21/12 14:30
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final String id;
    private final String nim;
    private final String nama;
    private final String barangId;
    private final String jenis; // RUSAK atau HILANG
    private final String keterangan;
    private final LocalDateTime waktu;
    private String status; // BARU atau SELESAI

    public Laporan(String id, String nim, String nama, String barangId, String jenis,
            String keterangan, LocalDateTime waktu, String status) {
        this.id = id;
        this.nim = nim;
        this.nama = nama;
        this.barangId = barangId;
        this.jenis = jenis;
        this.keterangan = keterangan;
        this.waktu = waktu;
        this.status = status;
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

    public String getJenis() {
        return jenis;
    }

    public String getKeterangan() {
        return keterangan;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    // bernilai true kalau laporan belum ditangani petugas
    public boolean baru() {
        return status.equals("BARU");
    }

    // mengubah data menjadi satu baris teks untuk dikirim ke aplikasi lewat TCP
    // kode lab diambil dari bagian id barang sebelum tanda -, misalnya L1-PC
    // menjadi L1
    // keterangan kosong diganti tanda - supaya jumlah kolom tetap
    public String keTeks(String namaBarang) {
        return String.join(",", id, nim, nama, barangId, namaBarang, barangId.substring(0, barangId.indexOf('-')),
                jenis, keterangan.isEmpty() ? "-" : keterangan, waktu.format(FORMAT), status);
    }

    // mengubah data menjadi satu baris CSV untuk disimpan di laporan.csv, waktunya
    // disimpan lengkap
    public String keCsv() {
        return String.join(",", id, nim, nama, barangId, jenis, keterangan.isEmpty() ? "-" : keterangan,
                waktu.toString(), status);
    }

    // kebalikan dari keCsv, membuat objek Laporan dari satu baris CSV
    public static Laporan dariCsv(String baris) {
        String[] k = baris.split(",", -1);
        return new Laporan(k[0], k[1], k[2], k[3], k[4], k[5].equals("-") ? "" : k[5], LocalDateTime.parse(k[6]), k[7]);
    }
}