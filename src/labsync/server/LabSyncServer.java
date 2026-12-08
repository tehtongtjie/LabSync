package labsync.server;

import labsync.jaringan.Protokol;
import labsync.jaringan.Siaran;
import labsync.model.Barang;
import labsync.model.Peminjaman;
import labsync.data.Penyimpanan;
import labsync.data.SumberInventaris;
import labsync.data.CekHariLibur;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * SERVER LabSync. Dijalankan di laptop petugas (ruang prodi), paling pertama.
 *
 * Argumen opsional (bisa digabung):
 * demo=10 -> lab dianggap buka sekarang dan tutup 10 menit lagi, "1 jam" pinjam
 * = 1 menit
 * tidak-aman -> sinkronisasi dimatikan, untuk demo race condition
 * paksa-libur -> pura-pura hari ini libur nasional
 */
public class LabSyncServer {

    public static void main(String[] args) throws IOException {
        boolean modeAman = true, paksaLibur = false;
        JamOperasional jam = JamOperasional.normal();
        for (String a : args) {
            if (a.equalsIgnoreCase("tidak-aman"))
                modeAman = false;
            if (a.equalsIgnoreCase("paksa-libur"))
                paksaLibur = true;
            if (a.toLowerCase().startsWith("demo="))
                jam = JamOperasional.demo(Integer.parseInt(a.substring(5)));
        }

        System.out.println(
                "===== LabSync: Peminjaman Alat Lab Real-time dengan Anti-Rebutan Berbasis Socket TCP/UDP =====");
        System.out.println("Sinkronisasi : " + (modeAman ? "AMAN (synchronized)" : "TIDAK AMAN (demo race condition)"));
        System.out.println(
                "Jam lab      : " + jam.teks() + (jam.isDemo() ? "  (MODE DEMO, 1 jam pinjam = 1 menit)" : ""));

        // MODUL 2 + 1: perbarui inventaris dari internet (kalau diatur), cek hari libur
        SumberInventaris.sinkronkan();
        String alasanTutup = paksaLibur ? "Hari libur (simulasi)" : CekHariLibur.cek();
        System.out.println("Hari ini     : " + (alasanTutup == null ? "hari kerja" : "LIBUR, " + alasanTutup));

        // MODUL 1: baca inventaris, pulihkan peminjaman, laporan, dan blokir dari file
        Penyimpanan file = new Penyimpanan();
        ManajerLab manajer = new ManajerLab(file, jam, alasanTutup, modeAman);
        Set<String> ipPetugas = file.bacaIpPetugas();
        System.out.println("Inventaris   : " + manajer.jumlahBarang() + " jenis barang di 4 lab, "
                + manajer.jumlahPinjamanAktif() + " pinjaman aktif dipulihkan dari file");
        System.out.println("IP petugas   : " + ipPetugas);

        // MODUL 6 + 3: thread penjadwal (siaran status, keterlambatan, pengingat,
        // penutupan)
        Siaran.Pengirim siaran = new Siaran.Pengirim(manajer.getSesi());
        Thread penjadwal = new Thread(() -> jalankanPenjadwal(manajer, siaran), "Penjadwal");
        penjadwal.setDaemon(true);
        penjadwal.start();

        // MODUL 3 + 5: satu thread untuk setiap aplikasi yang terhubung
        ExecutorService pool = Executors.newCachedThreadPool();
        try (ServerSocket serverSocket = new ServerSocket(Protokol.PORT_TCP)) {
            System.out.println("Server TCP   : port " + Protokol.PORT_TCP);
            System.out.println("Siaran UDP   : multicast " + Protokol.GRUP_MULTICAST + ":" + Protokol.PORT_UDP);
            tampilkanIP();
            System.out.println("Menunggu Aplikasi Lab dan Dashboard Petugas...\n");
            while (true) {
                Socket klien = serverSocket.accept();
                pool.execute(new HandlerKlien(klien, manajer, siaran, ipPetugas));
            }
        }
    }

    /**
     * Berjalan terus tiap 2 detik:
     * - siarkan status lab dan stok ke semua aplikasi
     * - umumkan pinjaman yang lewat batas waktu
     * - kirim pengingat 30 dan 10 menit sebelum lab tutup
     * - jalankan proses penutupan saat jam tutup (sekali sehari)
     */
    private static void jalankanPenjadwal(ManajerLab m, Siaran.Pengirim s) {
        Set<String> sudahDiumumkan = new HashSet<>();
        boolean pengingat30 = false, pengingat10 = false;
        LocalDate tanggalTutup = null;

        while (true) {
            JamOperasional jam = m.getJam();
            s.kirim(m.teksStatus());
            s.kirim(m.teksStok());

            for (Peminjaman p : m.daftarPinjaman(x -> x.getStatus().equals("DIPINJAM") && x.terlambat())) {
                if (sudahDiumumkan.add(p.getId())) {
                    String teks = p.getNama() + " terlambat mengembalikan " + m.namaBarang(p.getBarangId())
                            + " " + p.getLabAsal() + " (" + p.getId() + ")";
                    s.kirimEvent("TERLAMBAT", teks);
                    System.out.println("[TERLAMBAT] " + teks);
                }
            }

            if (jam.sedangBuka() && m.getAlasanTutup() == null) {
                long sisa = jam.menitMenujuTutup();
                if (sisa <= 30 && !pengingat30) {
                    pengingat30 = true;
                    s.kirimEvent("PENGINGAT",
                            "Lab tutup " + sisa + " menit lagi. Segera kembalikan barang yang dipinjam.");
                    System.out.println("[PENGINGAT] Lab tutup " + sisa + " menit lagi");
                }
                if (sisa <= 10 && !pengingat10) {
                    pengingat10 = true;
                    s.kirimEvent("PENGINGAT",
                            "Lab tutup " + sisa + " menit lagi! Barang yang belum kembali akan dicatat.");
                    System.out.println("[PENGINGAT] Lab tutup " + sisa + " menit lagi");
                }
            } else if (!jam.sedangBuka() && LocalTime.now().isAfter(jam.getTutup())
                    && !LocalDate.now().equals(tanggalTutup)) {
                tanggalTutup = LocalDate.now();
                // kalau petugas sudah menutup manual, laporan penutupan tidak perlu dibuat dua
                // kali
                if (m.getAlasanTutup() == null)
                    Aksi.penutupan(m, s);
            }

            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static void tampilkanIP() throws IOException {
        System.out.println("IP laptop ini (isi di Aplikasi Lab dan Dashboard Petugas):");
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp() || ni.isLoopback())
                continue;
            for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                if (a instanceof Inet4Address)
                    System.out.println("   " + a.getHostAddress() + "   (" + ni.getDisplayName() + ")");
            }
        }
        System.out.println("   localhost   (kalau di laptop yang sama)");
    }
}