package peminjaman;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Alat DEMO MODUL 4: banyak mahasiswa palsu berebut alat yang stoknya tinggal 1,
 * semuanya menekan "Pinjam" di detik yang PERSIS sama.
 *
 *  - Server normal        -> tepat 1 orang berhasil, sisanya HABIS.
 *  - Server "tidak-aman"  -> beberapa orang berhasil meminjam 1 unit yang sama (stok minus).
 *
 * Setelah selesai, semua pinjaman hasil uji dikembalikan otomatis supaya data bersih lagi.
 * Argumen opsional: [alamat IP server] [jumlah mahasiswa] [kode alat], misalnya: localhost 30 EXT
 */
public class UjiRebutan {

    public static void main(String[] args) throws InterruptedException {
        String host = args.length > 0 ? args[0] : "localhost";
        int jumlah = args.length > 1 ? Integer.parseInt(args[1]) : 30;
        String kode = args.length > 2 ? args[2] : "EXT";

        KlienTCP cek = new KlienTCP(host);
        String stokAwalTeks = stokDari(cek.kirim("DAFTAR"), kode);
        int stokAwal = Integer.parseInt(stokAwalTeks.split(" ")[0]);
        System.out.println("Stok sebelum uji : " + stokAwalTeks);

        List<String> berhasil = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch aba = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(jumlah);

        for (int i = 1; i <= jumlah; i++) {
            String nim = String.format("UJI%03d", i);
            pool.submit(() -> {
                KlienTCP klien = new KlienTCP(host);
                klien.kirim("DAFTAR");   // buka koneksi dulu sebelum aba-aba
                try {
                    aba.await();
                } catch (InterruptedException e) {
                    return;
                }
                String[] p = Protokol.pecah(klien.kirim(Protokol.gabung("PINJAM", nim, "Mahasiswa " + nim, kode)));
                if (p[0].equals("OK")) berhasil.add(p[1]);
                klien.tutup();
            });
        }

        System.out.println(jumlah + " mahasiswa siap merebut " + kode + ". Mulai!");
        Thread.sleep(500);
        aba.countDown();
        pool.shutdown();
        pool.awaitTermination(20, TimeUnit.SECONDS);

        String stokSesudah = stokDari(cek.kirim("DAFTAR"), kode);
        System.out.println("\nBerhasil meminjam : " + berhasil.size() + " orang " + berhasil);
        System.out.println("Stok setelah uji  : " + stokSesudah);
        System.out.println(berhasil.size() <= stokAwal
                ? "AMAN, yang berhasil meminjam tidak melebihi stok (" + stokAwal + " unit)."
                : "TERJADI RACE CONDITION! " + berhasil.size() + " orang berhasil meminjam, padahal stok cuma " + stokAwal + " unit.");

        for (String id : berhasil) cek.kirim(Protokol.gabung("KEMBALI", id));
        System.out.println("(Semua pinjaman hasil uji sudah dikembalikan. Stok sekarang: "
                + stokDari(cek.kirim("DAFTAR"), kode) + ")");
        cek.tutup();
    }

    private static String stokDari(String daftar, String kode) {
        for (String bagian : Protokol.pecah(daftar)) {
            String[] k = bagian.split(",");
            if (k[0].equals(kode) && k.length == 4) return k[2] + " dari " + k[3];
        }
        return "0 dari 0 (kode alat tidak ditemukan)";
    }
}
