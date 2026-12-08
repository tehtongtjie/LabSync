package labsync.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Laporan barang rusak atau hilang. Selama laporan masih BARU, satu unit barang itu
 * dianggap tidak bisa dipakai. Petugas menandai SELESAI setelah diperbaiki atau diganti.
 */
public class Laporan {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final String id;
    private final String nim;
    private final String nama;
    private final String barangId;
    private final String jenis;       // RUSAK atau HILANG
    private final String keterangan;
    private final LocalDateTime waktu;
    private String status;            // BARU atau SELESAI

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

    public String getId() { return id; }
    public String getNim() { return nim; }
    public String getNama() { return nama; }
    public String getBarangId() { return barangId; }
    public String getJenis() { return jenis; }
    public String getKeterangan() { return keterangan; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean baru() { return status.equals("BARU"); }

    public String keTeks(String namaBarang) {
        return String.join(",", id, nim, nama, barangId, namaBarang, barangId.substring(0, barangId.indexOf('-')),
                jenis, keterangan.isEmpty() ? "-" : keterangan, waktu.format(FORMAT), status);
    }

    public String keCsv() {
        return String.join(",", id, nim, nama, barangId, jenis, keterangan.isEmpty() ? "-" : keterangan,
                waktu.toString(), status);
    }

    public static Laporan dariCsv(String baris) {
        String[] k = baris.split(",", -1);
        return new Laporan(k[0], k[1], k[2], k[3], k[4], k[5].equals("-") ? "" : k[5], LocalDateTime.parse(k[6]), k[7]);
    }
}
