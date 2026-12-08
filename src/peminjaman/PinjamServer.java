package peminjaman;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Program PUSAT. Jalankan ini paling pertama.
 *
 * Argumen opsional (bisa dikombinasikan):
 *   tidak-aman   -> peminjaman tanpa sinkronisasi, untuk demo stok minus
 *   paksa-libur  -> pura-pura hari ini libur nasional
 *   demo-cepat   -> batas kembali 1 menit, supaya status TERLAMBAT cepat terlihat saat demo
 */
public class PinjamServer {

    public static void main(String[] args) throws IOException {
        boolean modeAman = true, paksaLibur = false, demoCepat = false;
        for (String a : args) {
            if (a.equalsIgnoreCase("tidak-aman")) modeAman = false;
            if (a.equalsIgnoreCase("paksa-libur")) paksaLibur = true;
            if (a.equalsIgnoreCase("demo-cepat")) demoCepat = true;
        }

        System.out.println("=== SERVER PEMINJAMAN ALAT LAB ===");
        System.out.println("Sinkronisasi   : " + (modeAman ? "AMAN (synchronized)" : "TIDAK AMAN (demo race condition)"));
        if (demoCepat) System.out.println("Batas kembali  : 1 menit (mode demo)");

        // MODUL 2 + 1: perbarui inventaris dari internet, simpan sebagai alat.csv
        SumberInventaris.sinkronkan();

        // MODUL 2: lab tutup saat hari libur nasional
        String alasanTutup = paksaLibur ? "Hari libur (simulasi)" : CekHariLibur.cek();
        System.out.println("Status lab     : " + (alasanTutup == null ? "BUKA" : "TUTUP, " + alasanTutup));

        // MODUL 1: baca alat.csv dan pulihkan pinjaman aktif dari peminjaman_aktif.csv
        ManajerPeminjaman manajer = new ManajerPeminjaman(new PenyimpananFile(), modeAman, demoCepat);
        System.out.println("Inventaris     : " + manajer.jumlahAlat() + " jenis alat, "
                + manajer.jumlahAktif() + " pinjaman aktif dipulihkan dari file");

        // MODUL 6 + 3: thread yang menyiarkan stok tiap 2 detik dan mengumumkan keterlambatan
        Siaran.Pengirim siaran = new Siaran.Pengirim();
        Thread penyiar = new Thread(() -> siarkanTerus(manajer, siaran), "Penyiar-UDP");
        penyiar.setDaemon(true);
        penyiar.start();

        // MODUL 3: thread pool, satu thread untuk setiap aplikasi yang terhubung
        ExecutorService pool = Executors.newCachedThreadPool();

        // MODUL 5: menunggu koneksi TCP
        try (ServerSocket serverSocket = new ServerSocket(Protokol.PORT_TCP)) {
            System.out.println("Server TCP     : port " + Protokol.PORT_TCP);
            System.out.println("Siaran UDP     : multicast " + Protokol.GRUP_MULTICAST + ":" + Protokol.PORT_UDP);
            tampilkanAlamatIP();
            System.out.println("Menunggu aplikasi mahasiswa dan petugas...\n");
            while (true) {
                Socket client = serverSocket.accept();
                pool.execute(new HandlerKlien(client, manajer, siaran, alasanTutup));
            }
        }
    }

    private static void siarkanTerus(ManajerPeminjaman manajer, Siaran.Pengirim siaran) {
        Set<String> sudahDiumumkan = new HashSet<>();
        while (true) {
            siaran.kirim(manajer.teksStok());
            for (Peminjaman p : manajer.salinanAktif()) {
                if (p.terlambat() && sudahDiumumkan.add(p.getId())) {
                    String teks = "TERLAMBAT: " + p.getNama() + " belum mengembalikan "
                            + manajer.namaAlat(p.getKodeAlat()) + " (" + p.getId() + ")";
                    System.out.println("[PERINGATAN] " + teks);
                    siaran.kirimEvent(teks);
                }
            }
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static void tampilkanAlamatIP() throws IOException {
        System.out.println("Alamat IP laptop ini (pakai di aplikasi mahasiswa/petugas):");
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp() || ni.isLoopback()) continue;
            for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                if (a instanceof Inet4Address) {
                    System.out.println("   " + a.getHostAddress() + "   (" + ni.getDisplayName() + ")");
                }
            }
        }
        System.out.println("   localhost   (kalau semua program di laptop yang sama)");
    }
}
