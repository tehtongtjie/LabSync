package labsync.server;

import labsync.model.Peminjaman;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Jam buka dan tutup lab (normalnya 08.00 sampai 17.00).
 *
 * Mode demo: lab dianggap baru saja buka dan akan tutup N menit lagi, serta
 * "1 jam" lama pinjam diperpendek jadi 1 menit. Jadi pengingat, keterlambatan,
 * dan penutupan lab bisa didemokan dalam beberapa menit.
 */
public class JamOperasional {

    private final LocalTime buka;
    private final LocalTime tutup;
    private final boolean demo;

    public JamOperasional(LocalTime buka, LocalTime tutup, boolean demo) {
        this.buka = buka;
        this.tutup = tutup;
        this.demo = demo;
    }

    public static JamOperasional normal() {
        return new JamOperasional(LocalTime.of(8, 0), LocalTime.of(17, 0), false);
    }

    public static JamOperasional demo(int tutupDalamMenit) {
        LocalTime sekarang = LocalTime.now().withSecond(0).withNano(0);
        return new JamOperasional(sekarang.minusMinutes(1), sekarang.plusMinutes(tutupDalamMenit), true);
    }

    public LocalTime getBuka() { return buka; }
    public LocalTime getTutup() { return tutup; }
    public boolean isDemo() { return demo; }

    public boolean sedangBuka() {
        LocalTime t = LocalTime.now();
        return !t.isBefore(buka) && t.isBefore(tutup);
    }

    public long menitMenujuTutup() {
        return Math.max(0, Duration.between(LocalTime.now(), tutup).toMinutes());
    }

    /** Batas kembali = sekarang + lama maksimal, tapi tidak boleh melewati jam tutup lab. */
    public LocalDateTime batasKembali(int maksJam) {
        LocalDateTime sekarang = LocalDateTime.now().withNano(0);
        LocalDateTime batas = demo ? sekarang.plusMinutes(maksJam) : sekarang.plusHours(maksJam);
        LocalDateTime jamTutup = sekarang.toLocalDate().atTime(tutup);
        return batas.isAfter(jamTutup) ? jamTutup : batas;
    }

    public String teks() {
        return buka.format(Peminjaman.JAM) + " - " + tutup.format(Peminjaman.JAM);
    }
}
