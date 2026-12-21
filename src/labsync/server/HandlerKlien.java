package labsync.server;

import labsync.jaringan.Protokol;
import labsync.jaringan.Siaran;
import labsync.model.Peminjaman;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;

// modul 3 dan 5, setiap objek HandlerKlien melayani satu koneksi TCP di thread-nya sendiri
// koneksinya bisa dari AplikasiLab, PetugasApp, UjiRebutan, atau ArenaRebutan
// sebagai pengganti login, perintah khusus petugas hanya diterima dari IP yang tercatat di petugas_ip.txt
public class HandlerKlien implements Runnable {

    private final Socket socket;
    // objek ManajerLab yang sama dipakai bersama oleh semua HandlerKlien, karena
    // itu method di dalamnya synchronized
    private final ManajerLab manajer;
    private final Siaran.Pengirim siaran;
    private final Set<String> ipPetugas;

    public HandlerKlien(Socket socket, ManajerLab manajer, Siaran.Pengirim siaran, Set<String> ipPetugas) {
        this.socket = socket;
        this.manajer = manajer;
        this.siaran = siaran;
        this.ipPetugas = ipPetugas;
    }

    @Override
    public void run() {
        // try-with-resources supaya socket, reader, dan writer otomatis ditutup saat
        // koneksi selesai
        // semua teks memakai UTF-8 supaya nama atau catatan yang berisi karakter khusus
        // tidak rusak
        // parameter true pada PrintWriter berarti setiap println langsung dikirim
        // (autoflush)
        try (Socket s = socket;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8),
                        true)) {
            String baris;
            // satu baris pesan masuk dibalas satu baris jawaban
            // readLine() bernilai null kalau aplikasi menutup koneksi, lalu perulangan
            // berhenti
            while ((baris = in.readLine()) != null)
                out.println(proses(baris.trim()));
        } catch (IOException e) {
            // koneksi putus tiba-tiba, cukup thread ini yang berhenti sedangkan server
            // tetap berjalan
        }
    }

    // mengecek apakah koneksi ini berasal dari komputer petugas
    // koneksi dari laptop server sendiri (localhost) juga dianggap petugas kalau
    // 127.0.0.1 ada di daftar
    private boolean petugas() {
        String ip = socket.getInetAddress().getHostAddress();
        return ipPetugas.contains(ip)
                || (socket.getInetAddress().isLoopbackAddress() && ipPetugas.contains("127.0.0.1"));
    }

    // membaca perintah lalu meneruskannya ke ManajerLab atau Aksi, hasilnya dikirim
    // balik sebagai balasan
    private String proses(String baris) {
        // pesan dipecah berdasarkan tanda |, bagian pertama adalah nama perintahnya
        String[] p = Protokol.pecah(baris);
        try {
            switch (p[0]) {
                // perintah yang boleh dikirim dari komputer mana saja
                case "DAFTAR":
                    return manajer.teksBarang();
                case "STATUS":
                    return manajer.teksStatus();
                case "LAPORAN":
                    return manajer.teksLaporan();
                case "BLOKIR":
                    return manajer.teksBlokir();
                case "PETUGAS":
                    // dipakai PetugasApp untuk mengecek apakah komputernya terdaftar sebagai
                    // petugas
                    return petugas() ? "OK" : "BUKAN";
                case "PINJAMAN":
                    return pinjaman(p[1]);
                case "PINJAM":
                    // nim dan nama dibersihkan dari karakter pemisah supaya format pesan dan CSV
                    // tidak rusak
                    return Aksi.pinjam(manajer, siaran, Protokol.bersihkan(p[1]), Protokol.bersihkan(p[2]), p[3], p[4]);
                case "KEMBALI":
                    // catatan boleh tidak dikirim, kalau tidak ada diganti teks kosong
                    return Aksi.kembali(manajer, siaran, p[1], p[2], p[3], p.length > 4 ? p[4] : "");
                case "LAPOR":
                    return Aksi.lapor(manajer, siaran, Protokol.bersihkan(p[1]), Protokol.bersihkan(p[2]), p[3], p[4]);
                default:
                    // bukan perintah umum, lanjut ke pengecekan perintah petugas di bawah
            }

            // perintah di bawah ini hanya boleh dari IP petugas
            if (!petugas()) {
                return Protokol.gabung("DITOLAK", "IP " + socket.getInetAddress().getHostAddress()
                        + " tidak terdaftar sebagai petugas (lihat petugas_ip.txt di server)");
            }
            switch (p[0]) {
                case "SETUJUI":
                    return Aksi.setujui(manajer, siaran, p[1]);
                case "TOLAK":
                    return Aksi.tolak(manajer, siaran, p[1]);
                case "VERIFIKASI":
                    return Aksi.verifikasi(manajer, siaran, p[1], p[2]);
                case "PERBAIKI":
                    return Aksi.perbaiki(manajer, siaran, p[1]);
                case "BEBASKAN":
                    return Aksi.bebaskan(manajer, siaran, p[1]);
                case "TUTUP":
                    return Aksi.penutupan(manajer, siaran);
                case "BUKA":
                    return Aksi.bukaLab(manajer, siaran);
                default:
                    return Protokol.gabung("ERROR", "Perintah tidak dikenal: " + p[0]);
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            // terjadi kalau bagian pesannya kurang, misalnya PINJAM tanpa id barang
            // dibalas pesan error supaya server tidak berhenti karena satu pesan yang salah
            return Protokol.gabung("ERROR", "Format pesan salah: " + baris);
        }
    }

    // mengambil daftar pinjaman sesuai filter yang diminta aplikasi
    private String pinjaman(String filter) {
        switch (filter) {
            // pinjaman yang barangnya masih di tangan mahasiswa
            case "AKTIF":
                return manajer.teksPinjaman(Peminjaman::masihAktif);
            // barang yang sudah dikembalikan dan menunggu dicek petugas
            case "CEK":
                return manajer.teksPinjaman(Peminjaman::perluDicek);
            // semua pinjaman hari ini
            case "HARIINI":
                return manajer.teksPinjaman(Peminjaman::hariIni);
            default:
                // filter NIM:xxx untuk menampilkan pinjaman milik satu mahasiswa
                if (filter.startsWith("NIM:")) {
                    String nim = filter.substring(4);
                    return manajer.teksPinjaman(x -> x.getNim().equals(nim));
                }
                return Protokol.gabung("ERROR", "Filter tidak dikenal");
        }
    }
}