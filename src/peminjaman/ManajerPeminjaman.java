package peminjaman;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MODUL 4 (Sinkronisasi): "otak" peminjaman yang dipakai bersama oleh semua thread.
 *
 * Masalah utama: meminjam itu dua langkah, CEK lalu AKSI.
 *     if (alat.getTersedia() > 0)   // 1. cek: masih ada?
 *         alat.kurangi();           // 2. aksi: ambil satu
 * Kalau stok tinggal 1 dan dua mahasiswa menekan "Pinjam" bersamaan, keduanya bisa lolos
 * pengecekan sebelum salah satu sempat mengurangi stok. Hasilnya 2 orang meminjam
 * 1 unit, dan stok jadi -1. Ini disebut race condition jenis "check-then-act".
 *
 * Solusi: seluruh langkah cek dan aksi dibungkus synchronized (this), jadi hanya satu
 * thread yang bisa berada di dalamnya pada satu waktu.
 *
 * Server bisa dijalankan dengan argumen "tidak-aman" untuk mematikan pengaman ini (demo).
 */
public class ManajerPeminjaman {

    private final boolean modeAman;
    private final boolean demoCepat;
    private final PenyimpananFile file;
    private final Map<String, Alat> daftarAlat;
    private final Map<String, Peminjaman> aktif = Collections.synchronizedMap(new LinkedHashMap<>());
    private final AtomicInteger nomorTerakhir = new AtomicInteger(0);

    public ManajerPeminjaman(PenyimpananFile file, boolean modeAman, boolean demoCepat) throws IOException {
        this.file = file;
        this.modeAman = modeAman;
        this.demoCepat = demoCepat;
        this.daftarAlat = file.bacaAlat();

        // Pulihkan pinjaman yang belum kembali dari file (data tidak hilang walau server mati)
        for (Peminjaman p : file.bacaPinjamanAktif()) {
            Alat a = daftarAlat.get(p.getKodeAlat());
            if (a == null) continue;
            a.kurangi();
            aktif.put(p.getId(), p);
            int angka = Integer.parseInt(p.getId().substring(3));
            if (angka > nomorTerakhir.get()) nomorTerakhir.set(angka);
        }
    }

    public int jumlahAlat() { return daftarAlat.size(); }
    public int jumlahAktif() { return aktif.size(); }

    /** @return balasan siap kirim: OK|..., HABIS|..., atau DITOLAK|... */
    public String pinjam(String nim, String nama, String kode) {
        if (modeAman) {
            synchronized (this) {
                return pinjamInti(nim, nama, kode);
            }
        }
        return pinjamInti(nim, nama, kode);   // tanpa kunci, khusus demo
    }

    private String pinjamInti(String nim, String nama, String kode) {
        Alat alat = daftarAlat.get(kode);
        if (alat == null) {
            return Protokol.gabung("DITOLAK", "Alat " + kode + " tidak ada");
        }
        if (jumlahPinjamanMilik(nim) >= Protokol.MAKS_PINJAM_PER_MAHASISWA) {
            return Protokol.gabung("DITOLAK", "Maksimal " + Protokol.MAKS_PINJAM_PER_MAHASISWA + " alat per mahasiswa");
        }

        if (alat.getTersedia() <= 0) {                    // 1. CEK
            return Protokol.gabung("HABIS", kode);
        }
        if (!modeAman) jeda(5);                           //    celah tempat thread lain menyela
        alat.kurangi();                                   // 2. AKSI

        String id = String.format("PJ-%04d", nomorTerakhir.incrementAndGet());
        LocalDateTime sekarang = LocalDateTime.now().withNano(0);
        LocalDateTime batas = demoCepat ? sekarang.plusMinutes(1) : sekarang.plusHours(alat.getMaksJam());
        Peminjaman p = new Peminjaman(id, nim, nama, kode, sekarang, batas);
        aktif.put(id, p);

        file.simpanPinjamanAktif(salinanAktif());
        file.catatRiwayat("PINJAM", p, "batas " + batas.format(Peminjaman.JAM));
        return Protokol.gabung("OK", id, kode, batas.format(Peminjaman.JAM));
    }

    public synchronized String kembalikan(String id) {
        Peminjaman p = aktif.remove(id);
        if (p == null) {
            return Protokol.gabung("ERROR", "Pinjaman " + id + " tidak ditemukan atau sudah kembali");
        }
        daftarAlat.get(p.getKodeAlat()).tambah();
        long telat = p.menitTerlambat();
        file.simpanPinjamanAktif(salinanAktif());
        file.catatRiwayat("KEMBALI", p, "terlambat " + telat + " menit");
        return Protokol.gabung("OK", id, "terlambat " + telat + " menit");
    }

    public Peminjaman cari(String id) {
        return aktif.get(id);
    }

    public String namaAlat(String kode) {
        Alat a = daftarAlat.get(kode);
        return a == null ? kode : a.getNama();
    }

    /** ALAT|PRJ,Proyektor Epson,2,3|... (untuk tabel di aplikasi) */
    public synchronized String teksDaftarAlat() {
        StringBuilder sb = new StringBuilder("ALAT");
        for (Alat a : daftarAlat.values()) {
            sb.append('|').append(a.getKode()).append(',').append(a.getNama())
              .append(',').append(a.getTersedia()).append(',').append(a.getTotal());
        }
        return sb.toString();
    }

    /** STOK|PRJ,2,3|... (versi ringkas untuk siaran UDP) */
    public synchronized String teksStok() {
        StringBuilder sb = new StringBuilder("STOK");
        for (Alat a : daftarAlat.values()) {
            sb.append('|').append(a.getKode()).append(',').append(a.getTersedia()).append(',').append(a.getTotal());
        }
        return sb.toString();
    }

    /** @param nim null = semua pinjaman aktif (untuk petugas) */
    public String teksPinjaman(String nim) {
        StringBuilder sb = new StringBuilder("DATA");
        for (Peminjaman p : salinanAktif()) {
            if (nim == null || p.getNim().equals(nim)) sb.append('|').append(p.keTeks());
        }
        return sb.toString();
    }

    public List<Peminjaman> salinanAktif() {
        synchronized (aktif) {   // wajib saat iterasi synchronizedMap
            return new ArrayList<>(aktif.values());
        }
    }

    private int jumlahPinjamanMilik(String nim) {
        int n = 0;
        for (Peminjaman p : salinanAktif()) {
            if (p.getNim().equals(nim)) n++;
        }
        return n;
    }

    private static void jeda(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
