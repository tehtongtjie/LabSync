package labsync.model;

import labsync.jaringan.Protokol;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Satu transaksi pinjam.
 *
 * Alur status:
 *   MENUNGGU      -> pinjam lintas lab, menunggu persetujuan petugas
 *   DIPINJAM      -> barang di tangan mahasiswa
 *   DIKEMBALIKAN  -> mahasiswa sudah menaruh kembali, menunggu dicek petugas (CCTV / saat mengunci lab)
 *   TIDAK_KEMBALI -> lab sudah tutup tapi barang belum dikembalikan
 *   SELESAI       -> petugas sudah memastikan barang kembali dalam kondisi baik
 *   RUSAK / HILANG-> hasil pengecekan petugas, mahasiswa diblokir sampai urusan selesai
 *   DITOLAK       -> permintaan lintas lab ditolak
 */
public class Peminjaman {

    public static final DateTimeFormatter JAM = DateTimeFormatter.ofPattern("HH:mm");

    private final String id;
    private final String nim;
    private final String nama;
    private final String barangId;
    private final String lokasi;          // lab tempat barang akan dipakai
    private final LocalDateTime waktuPinjam;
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

    public String getId() { return id; }
    public String getNim() { return nim; }
    public String getNama() { return nama; }
    public String getBarangId() { return barangId; }
    public String getLabAsal() { return barangId.substring(0, barangId.indexOf('-')); }
    public String getLokasi() { return lokasi; }
    public LocalDateTime getWaktuPinjam() { return waktuPinjam; }
    public LocalDateTime getBatas() { return batas; }
    public String getStatus() { return status; }
    public String getCatatan() { return catatan; }

    public void setStatus(String status) { this.status = status; }
    public void setBatas(LocalDateTime batas) { this.batas = batas; }
    public void setCatatan(String catatan) { this.catatan = Protokol.bersihkan(catatan); }

    public boolean lintasLab() { return !getLabAsal().equals(lokasi); }

    /** Masih "dipegang" mahasiswa, jadi dihitung untuk batas maksimal pinjam. */
    public boolean masihAktif() {
        return status.equals("MENUNGGU") || status.equals("DIPINJAM") || status.equals("TIDAK_KEMBALI");
    }

    public boolean perluDicek() {
        return status.equals("DIKEMBALIKAN") || status.equals("TIDAK_KEMBALI");
    }

    public boolean terlambat() {
        return status.equals("TIDAK_KEMBALI") || (status.equals("DIPINJAM") && LocalDateTime.now().isAfter(batas));
    }

    public long menitTerlambat() {
        return Math.max(0, Duration.between(batas, LocalDateTime.now()).toMinutes());
    }

    public boolean hariIni() {
        return waktuPinjam.toLocalDate().equals(LocalDateTime.now().toLocalDate());
    }

    public String keTeks(String namaBarang) {
        return String.join(",", id, nim, nama, barangId, namaBarang, getLabAsal(), lokasi,
                waktuPinjam.format(JAM), batas.format(JAM), status, terlambat() ? "1" : "0",
                catatan.isEmpty() ? "-" : catatan);
    }

    public String keCsv() {
        return String.join(",", id, nim, nama, barangId, lokasi, waktuPinjam.toString(), batas.toString(),
                status, catatan.isEmpty() ? "-" : catatan);
    }

    public static Peminjaman dariCsv(String baris) {
        String[] k = baris.split(",", -1);
        return new Peminjaman(k[0], k[1], k[2], k[3], k[4], LocalDateTime.parse(k[5]), LocalDateTime.parse(k[6]),
                k[7], k[8].equals("-") ? "" : k[8]);
    }
}
