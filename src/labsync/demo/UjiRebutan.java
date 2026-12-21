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

// alat demo modul 4 versi terminal
// sejumlah mahasiswa uji dari satu lab berebut barang yang stoknya tinggal 1
// setiap mahasiswa berjalan di thread sendiri dan semuanya menunggu aba-aba yang sama (CountDownLatch),
// sehingga permintaan PINJAM terkirim hampir bersamaan
// hasil yang diharapkan:
//   server normal      jumlah yang berhasil tidak pernah melebihi stok
//   server tidak-aman  banyak yang berhasil untuk satu unit yang sama, stok jadi minus
// setelah uji selesai, semua pinjaman uji dikembalikan dan diverifikasi otomatis supaya data kembali bersih
// argumen opsional: [IP server] [jumlah mahasiswa] [id barang], contoh: localhost 30 L1-LCD
public class UjiRebutan {

    public static void main(String[] args) throws InterruptedException {
        // nilai bawaan dipakai kalau argumen tidak diberikan
        String host = args.length > 0 ? args[0] : "localhost";
        int jumlah = args.length > 1 ? Integer.parseInt(args[1]) : 30;
        String barangId = args.length > 2 ? args[2] : "L1-LCD";
        // dua huruf pertama id barang adalah kode labnya, mahasiswa uji meminjam dari
        // lab yang sama
        String lab = barangId.substring(0, 2);

        // koneksi utama untuk mengecek stok dan membersihkan data uji
        KlienTCP cek = new KlienTCP(host);
        int stokAwal = stok(cek.kirim("DAFTAR"), barangId);
        System.out.println("Barang       : " + barangId + ", stok sebelum uji = " + stokAwal);
        if (stokAwal <= 0) {
            System.out.println("Stok sedang 0. Selesaikan dulu pinjamannya lewat Dashboard Petugas, lalu ulangi.");
            return;
        }

        // daftar pinjaman yang berhasil dengan format "id,nim"
        // synchronizedList karena diisi oleh banyak thread sekaligus
        List<String> berhasil = Collections.synchronizedList(new ArrayList<>());
        // semua thread tertahan di await() sampai countDown() dipanggil sekali
        CountDownLatch aba = new CountDownLatch(1);
        // jumlah thread disamakan dengan jumlah mahasiswa supaya semuanya bisa menunggu
        // di saat yang sama
        ExecutorService pool = Executors.newFixedThreadPool(jumlah);
        for (int i = 1; i <= jumlah; i++) {
            String nim = String.format("UJI%03d", i);
            pool.submit(() -> {
                // setiap mahasiswa punya koneksi TCP sendiri
                KlienTCP klien = new KlienTCP(host);
                klien.kirim("STATUS"); // koneksi dibuka lebih dulu agar saat aba-aba tinggal kirim
                try {
                    aba.await();
                } catch (InterruptedException e) {
                    return;
                }
                String[] p = Protokol
                        .pecah(klien.kirim(Protokol.gabung("PINJAM", nim, "Mahasiswa " + nim, lab, barangId)));
                if (p[0].equals("OK"))
                    berhasil.add(p[1] + "," + nim);
                // alasan penolakan dicetak sekali saja dari mahasiswa pertama, misalnya kalau
                // lab sedang tutup
                else if (p[0].equals("DITOLAK") && berhasil.isEmpty() && nim.equals("UJI001"))
                    System.out.println("Info: " + p[1]);
                klien.tutup();
            });
        }

        System.out.println(jumlah + " mahasiswa di " + Protokol.namaLab(lab) + " siap berebut. Mulai!");
        // beri waktu semua thread tersambung dan siap
        Thread.sleep(500);
        // aba-aba, semua thread mulai mengirim PINJAM bersamaan
        aba.countDown();
        pool.shutdown();
        // menunggu semua thread selesai, paling lama 20 detik
        pool.awaitTermination(20, TimeUnit.SECONDS);

        // hasil dibandingkan dengan stok awal, lebih dari stok berarti terjadi race
        // condition
        System.out.println("\nBerhasil meminjam : " + berhasil.size() + " orang");
        System.out.println("Stok setelah uji  : " + stok(cek.kirim("DAFTAR"), barangId));
        System.out.println(berhasil.size() <= stokAwal
                ? "AMAN, yang berhasil tidak melebihi stok (" + stokAwal + " unit)."
                : "TERJADI RACE CONDITION! " + berhasil.size() + " orang berhasil, padahal stok cuma " + stokAwal
                        + " unit.");

        // membersihkan data uji, setiap pinjaman dikembalikan lalu diverifikasi baik
        // VERIFIKASI hanya diterima dari IP petugas, jadi uji ini harus dijalankan di
        // laptop server
        for (String b : berhasil) {
            String[] k = b.split(",");
            cek.kirim(Protokol.gabung("KEMBALI", k[0], k[1], "BAIK", "uji otomatis"));
            cek.kirim(Protokol.gabung("VERIFIKASI", k[0], "BAIK"));
        }
        System.out.println(
                "(Pinjaman hasil uji sudah dibersihkan. Stok sekarang: " + stok(cek.kirim("DAFTAR"), barangId) + ")");
        cek.tutup();
    }

    // mengambil stok tersedia suatu barang dari balasan DAFTAR, kolom ke-6 adalah
    // jumlah tersedia
    // hasilnya 0 kalau barang tidak ditemukan atau server tidak bisa dihubungi
    private static int stok(String daftar, String barangId) {
        for (String bagian : Protokol.pecah(daftar)) {
            String[] k = bagian.split(",");
            if (k[0].equals(barangId) && k.length >= 6)
                return Integer.parseInt(k[5]);
        }
        return 0;
    }
}