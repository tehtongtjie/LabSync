package labsync.demo;

import labsync.jaringan.Protokol;
import labsync.jaringan.KlienTCP;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Alat DEMO MODUL 4: banyak mahasiswa palsu di komputer lab yang sama berebut
 * barang
 * yang stoknya tinggal 1, semuanya menekan "Pinjam" di detik yang PERSIS sama.
 *
 * - Server normal -> yang berhasil tidak pernah melebihi stok.
 * - Server "tidak-aman" -> banyak yang berhasil meminjam 1 unit yang sama (stok
 * minus).
 *
 * Setelah uji, semua pinjaman uji dikembalikan dan diverifikasi otomatis supaya
 * data bersih lagi.
 * Argumen opsional: [IP server] [jumlah mahasiswa] [id barang], misalnya:
 * localhost 30 L1-LCD
 */
public class UjiRebutan {

    public static void main(String[] args) throws InterruptedException {
        String host = args.length > 0 ? args[0] : "localhost";
        int jumlah = args.length > 1 ? Integer.parseInt(args[1]) : 30;
        String barangId = args.length > 2 ? args[2] : "L1-LCD";
        String lab = barangId.substring(0, 2);

        KlienTCP cek = new KlienTCP(host);
        int stokAwal = stok(cek.kirim("DAFTAR"), barangId);
        System.out.println("Barang       : " + barangId + ", stok sebelum uji = " + stokAwal);
        if (stokAwal <= 0) {
            System.out.println("Stok sedang 0. Selesaikan dulu pinjamannya lewat Dashboard Petugas, lalu ulangi.");
            return;
        }

        List<String> berhasil = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch aba = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(jumlah);
        for (int i = 1; i <= jumlah; i++) {
            String nim = String.format("UJI%03d", i);
            pool.submit(() -> {
                KlienTCP klien = new KlienTCP(host);
                klien.kirim("STATUS"); // buka koneksi dulu sebelum aba-aba
                try {
                    aba.await();
                } catch (InterruptedException e) {
                    return;
                }
                String[] p = Protokol
                        .pecah(klien.kirim(Protokol.gabung("PINJAM", nim, "Mahasiswa " + nim, lab, barangId)));
                if (p[0].equals("OK"))
                    berhasil.add(p[1] + "," + nim);
                else if (p[0].equals("DITOLAK") && berhasil.isEmpty() && nim.equals("UJI001"))
                    System.out.println("Info: " + p[1]);
                klien.tutup();
            });
        }

        System.out.println(jumlah + " mahasiswa di " + Protokol.namaLab(lab) + " siap berebut. Mulai!");
        Thread.sleep(500);
        aba.countDown();
        pool.shutdown();
        pool.awaitTermination(20, TimeUnit.SECONDS);

        System.out.println("\nBerhasil meminjam : " + berhasil.size() + " orang");
        System.out.println("Stok setelah uji  : " + stok(cek.kirim("DAFTAR"), barangId));
        System.out.println(berhasil.size() <= stokAwal
                ? "AMAN, yang berhasil tidak melebihi stok (" + stokAwal + " unit)."
                : "TERJADI RACE CONDITION! " + berhasil.size() + " orang berhasil, padahal stok cuma " + stokAwal
                        + " unit.");

        for (String b : berhasil) {
            String[] k = b.split(",");
            cek.kirim(Protokol.gabung("KEMBALI", k[0], k[1], "BAIK", "uji otomatis"));
            cek.kirim(Protokol.gabung("VERIFIKASI", k[0], "BAIK"));
        }
        System.out.println(
                "(Pinjaman hasil uji sudah dibersihkan. Stok sekarang: " + stok(cek.kirim("DAFTAR"), barangId) + ")");
        cek.tutup();
    }

    private static int stok(String daftar, String barangId) {
        for (String bagian : Protokol.pecah(daftar)) {
            String[] k = bagian.split(",");
            if (k[0].equals(barangId) && k.length >= 6)
                return Integer.parseInt(k[5]);
        }
        return 0;
    }
}