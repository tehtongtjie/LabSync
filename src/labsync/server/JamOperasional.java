package labsync.server;

import labsync.model.Peminjaman;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

// mengatur jam buka dan jam tutup lab, normalnya pukul 08.00 sampai 17.00
// ada juga mode demo, lab dianggap baru saja buka dan akan tutup beberapa menit lagi
// di mode demo lama pinjam 1 jam dihitung 1 menit, jadi pengingat, keterlambatan,
// dan penutupan lab bisa ditunjukkan saat presentasi tanpa menunggu berjam-jam
public class JamOperasional {

    private final LocalTime buka;
    private final LocalTime tutup;
    private final boolean demo;

    public JamOperasional(LocalTime buka, LocalTime tutup, boolean demo) {
        this.buka = buka;
        this.tutup = tutup;
        this.demo = demo;
    }

    // jam operasional asli lab, 08.00 sampai 17.00
    public static JamOperasional normal() {
        return new JamOperasional(LocalTime.of(8, 0), LocalTime.of(17, 0), false);
    }

    // jam operasional untuk demo, dipakai saat server dijalankan dengan argumen
    // demo=N
    // jam buka dibuat 1 menit yang lalu supaya lab langsung dianggap buka saat
    // server menyala
    public static JamOperasional demo(int tutupDalamMenit) {
        LocalTime sekarang = LocalTime.now().withSecond(0).withNano(0);
        return new JamOperasional(sekarang.minusMinutes(1), sekarang.plusMinutes(tutupDalamMenit), true);
    }

    public LocalTime getBuka() {
        return buka;
    }

    public LocalTime getTutup() {
        return tutup;
    }

    public boolean isDemo() {
        return demo;
    }

    // lab dianggap buka mulai tepat jam buka sampai sebelum jam tutup
    public boolean sedangBuka() {
        LocalTime t = LocalTime.now();
        return !t.isBefore(buka) && t.isBefore(tutup);
    }

    // sisa menit sampai lab tutup, dipakai untuk pengingat 30 dan 10 menit
    // kalau sudah lewat jam tutup hasilnya 0, bukan angka minus
    public long menitMenujuTutup() {
        return Math.max(0, Duration.between(LocalTime.now(), tutup).toMinutes());
    }

    // menghitung batas waktu pengembalian barang, yaitu waktu sekarang ditambah
    // lama pinjam maksimal
    // kalau hasilnya melewati jam tutup, batasnya dipotong menjadi jam tutup karena
    // semua barang wajib kembali sebelum lab tutup
    public LocalDateTime batasKembali(int maksJam) {
        LocalDateTime sekarang = LocalDateTime.now().withNano(0);
        // di mode demo satuan jam diganti menit
        LocalDateTime batas = demo ? sekarang.plusMinutes(maksJam) : sekarang.plusHours(maksJam);
        LocalDateTime jamTutup = sekarang.toLocalDate().atTime(tutup);
        return batas.isAfter(jamTutup) ? jamTutup : batas;
    }

    // teks jam operasional untuk ditampilkan, misalnya 08.00 - 17.00
    public String teks() {
        return buka.format(Peminjaman.JAM) + " - " + tutup.format(Peminjaman.JAM);
    }
}