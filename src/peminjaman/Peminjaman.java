package peminjaman;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Satu transaksi pinjam: siapa meminjam alat apa, kapan, dan sampai jam berapa. */
public class Peminjaman {

    public static final DateTimeFormatter JAM = DateTimeFormatter.ofPattern("HH:mm");

    private final String id;
    private final String nim;
    private final String nama;
    private final String kodeAlat;
    private final LocalDateTime waktuPinjam;
    private final LocalDateTime batasKembali;

    public Peminjaman(String id, String nim, String nama, String kodeAlat,
                      LocalDateTime waktuPinjam, LocalDateTime batasKembali) {
        this.id = id;
        this.nim = nim;
        this.nama = nama;
        this.kodeAlat = kodeAlat;
        this.waktuPinjam = waktuPinjam;
        this.batasKembali = batasKembali;
    }

    public String getId() { return id; }
    public String getNim() { return nim; }
    public String getNama() { return nama; }
    public String getKodeAlat() { return kodeAlat; }
    public LocalDateTime getWaktuPinjam() { return waktuPinjam; }
    public LocalDateTime getBatasKembali() { return batasKembali; }

    public boolean terlambat() {
        return LocalDateTime.now().isAfter(batasKembali);
    }

    public long menitTerlambat() {
        long menit = Duration.between(batasKembali, LocalDateTime.now()).toMinutes();
        return Math.max(0, menit);
    }

    /** Format untuk dikirim lewat jaringan: PJ-0007,nim,nama,PRJ,14:30,17:30,0 */
    public String keTeks() {
        return String.join(",", id, nim, nama, kodeAlat,
                waktuPinjam.format(JAM), batasKembali.format(JAM), terlambat() ? "1" : "0");
    }

    /** Format untuk disimpan ke file CSV (waktu lengkap dengan tanggal). */
    public String keCsv() {
        return String.join(",", id, nim, nama, kodeAlat,
                waktuPinjam.toString(), batasKembali.toString());
    }

    public static Peminjaman dariCsv(String baris) {
        String[] k = baris.split(",");
        return new Peminjaman(k[0], k[1], k[2], k[3],
                LocalDateTime.parse(k[4]), LocalDateTime.parse(k[5]));
    }
}
