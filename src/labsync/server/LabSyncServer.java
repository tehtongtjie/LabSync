package labsync.server;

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

import labsync.data.CekHariLibur;
import labsync.data.Penyimpanan;
import labsync.data.SumberInventaris;
import labsync.jaringan.Protokol;
import labsync.jaringan.Siaran;
import labsync.model.Peminjaman;

// server LabSync, dijalankan paling pertama di laptop server yang ada di ruang prodi
// argumen yang bisa ditambahkan saat menjalankan server (boleh digabung):
//   demo=10      lab dianggap buka sekarang dan tutup 10 menit lagi, 1 jam pinjam dihitung 1 menit
//   tidak-aman   sinkronisasi dimatikan, khusus untuk demo race condition
//   paksa-libur  hari ini dianggap libur nasional sehingga lab tutup
public class LabSyncServer {

    public static void main(String[] args) throws IOException {
        // pengaturan bawaan: mode aman, bukan hari libur, dan jam operasional asli
        boolean modeAman = true, paksaLibur = false;
        JamOperasional jam = JamOperasional.normal();
        // membaca argumen satu per satu
        for (String a : args) {
            if (a.equalsIgnoreCase("tidak-aman"))
                modeAman = false;
            if (a.equalsIgnoreCase("paksa-libur"))
                paksaLibur = true;
            // angka setelah "demo=" adalah berapa menit lagi lab tutup
            if (a.toLowerCase().startsWith("demo="))
                jam = JamOperasional.demo(Integer.parseInt(a.substring(5)));
        }

        // informasi awal di terminal supaya terlihat server berjalan dengan mode apa
        System.out.println(
                "===== LabSync: Peminjaman Alat Lab Real-time dengan Anti-Rebutan Berbasis Socket TCP/UDP =====");
        System.out.println("Sinkronisasi : " + (modeAman ? "AMAN (synchronized)" : "TIDAK AMAN (demo race condition)"));
        System.out.println(
                "Jam lab      : " + jam.teks() + (jam.isDemo() ? "  (MODE DEMO, 1 jam pinjam = 1 menit)" : ""));

        // modul 1 dan 2: mengunduh inventaris terbaru dari internet (kalau alamatnya
        // diatur), lalu cek hari libur
        SumberInventaris.sinkronkan();
        String alasanTutup = paksaLibur ? "Hari libur (simulasi)" : CekHariLibur.cek();
        System.out.println("Hari ini     : " + (alasanTutup == null ? "hari kerja" : "LIBUR, " + alasanTutup));

        // modul 1: membaca inventaris serta memulihkan peminjaman, laporan, dan blokir
        // dari file
        Penyimpanan file = new Penyimpanan();
        ManajerLab manajer = new ManajerLab(file, jam, alasanTutup, modeAman);
        Set<String> ipPetugas = file.bacaIpPetugas();
        System.out.println("Inventaris   : " + manajer.jumlahBarang() + " jenis barang di 4 lab, "
                + manajer.jumlahPinjamanAktif() + " pinjaman aktif dipulihkan dari file");
        System.out.println("IP petugas   : " + ipPetugas);

        // modul 3 dan 6: thread penjadwal yang mengirim siaran status, keterlambatan,
        // pengingat, dan penutupan
        Siaran.Pengirim siaran = new Siaran.Pengirim(manajer.getSesi());
        Thread penjadwal = new Thread(() -> jalankanPenjadwal(manajer, siaran), "Penjadwal");
        // daemon berarti thread ini ikut berhenti saat program server ditutup
        penjadwal.setDaemon(true);
        penjadwal.start();

        // modul 3 dan 5: setiap aplikasi yang tersambung dilayani satu thread
        // HandlerKlien
        // cached thread pool membuat thread baru kalau perlu dan memakai ulang thread
        // yang sudah selesai
        ExecutorService pool = Executors.newCachedThreadPool();
        try (ServerSocket serverSocket = new ServerSocket(Protokol.PORT_TCP)) {
            System.out.println("Server TCP   : port " + Protokol.PORT_TCP);
            System.out.println("Siaran UDP   : multicast " + Protokol.GRUP_MULTICAST + ":" + Protokol.PORT_UDP);
            tampilkanIP();
            System.out.println("Menunggu Aplikasi Lab dan Dashboard Petugas...\n");
            // server terus menunggu koneksi baru, accept() berhenti di sini sampai ada
            // aplikasi yang tersambung
            while (true) {
                Socket klien = serverSocket.accept();
                pool.execute(new HandlerKlien(klien, manajer, siaran, ipPetugas));
            }
        }
    }

    // isi thread penjadwal, berjalan terus setiap 2 detik untuk:
    // 1. menyiarkan status lab dan stok terbaru ke semua aplikasi
    // 2. mengumumkan pinjaman yang sudah lewat batas waktu
    // 3. mengirim pengingat 30 dan 10 menit sebelum lab tutup
    // 4. menjalankan proses penutupan saat jam tutup, cukup sekali dalam sehari
    private static void jalankanPenjadwal(ManajerLab m, Siaran.Pengirim s) {
        // id pinjaman yang keterlambatannya sudah diumumkan, supaya tidak diumumkan
        // berulang tiap 2 detik
        Set<String> sudahDiumumkan = new HashSet<>();
        // penanda supaya setiap pengingat hanya dikirim sekali
        boolean pengingat30 = false, pengingat10 = false;
        // tanggal terakhir proses penutupan dijalankan
        LocalDate tanggalTutup = null;

        while (true) {
            JamOperasional jam = m.getJam();
            // status dan stok dikirim ulang terus, jadi kalau ada paket UDP yang hilang
            // akan tertutup oleh paket berikutnya
            s.kirim(m.teksStatus());
            s.kirim(m.teksStok());

            // mencari pinjaman yang masih dipinjam tetapi sudah lewat batas kembali
            for (Peminjaman p : m.daftarPinjaman(x -> x.getStatus().equals("DIPINJAM") && x.terlambat())) {
                // add() bernilai false kalau id sudah ada di set, berarti sudah pernah
                // diumumkan
                if (sudahDiumumkan.add(p.getId())) {
                    String teks = p.getNama() + " terlambat mengembalikan " + m.namaBarang(p.getBarangId())
                            + " " + p.getLabAsal() + " (" + p.getId() + ")";
                    s.kirimEvent("TERLAMBAT", teks);
                    System.out.println("[TERLAMBAT] " + teks);
                }
            }

            if (jam.sedangBuka() && m.getAlasanTutup() == null) {
                // selama lab buka, cek apakah sudah waktunya mengirim pengingat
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
                // sudah lewat jam tutup dan hari ini belum diproses, maka penutupan dijalankan
                tanggalTutup = LocalDate.now();
                // kalau petugas sudah menutup lab secara manual, laporan penutupan tidak dibuat
                // lagi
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

    // menampilkan semua alamat IPv4 laptop server di terminal
    // alamat ini yang diisi di AplikasiLab dan PetugasApp supaya bisa tersambung ke
    // server
    private static void tampilkanIP() throws IOException {
        System.out.println("IP laptop ini (isi di Aplikasi Lab dan Dashboard Petugas):");
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            // jaringan yang mati dan alamat loopback dilewati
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