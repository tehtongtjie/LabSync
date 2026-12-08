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

/**
 * MODUL 3 + 5: melayani SATU koneksi TCP dari aplikasi Java (Petugas, Papan
 * Lab, Uji Rebutan)
 * di thread-nya sendiri.
 *
 * Pengganti login petugas: perintah yang mengubah data (setujui, verifikasi,
 * bebaskan, ...)
 * hanya diterima dari IP yang terdaftar di petugas_ip.txt.
 */
public class HandlerKlien implements Runnable {

    private final Socket socket;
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
        try (Socket s = socket;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8),
                        true)) {
            String baris;
            // readLine() = null kalau aplikasi menutup koneksi. Server tidak ikut mati.
            while ((baris = in.readLine()) != null)
                out.println(proses(baris.trim()));
        } catch (IOException e) {
            // aplikasi putus tiba-tiba, thread ini selesai, server tetap jalan
        }
    }

    private boolean petugas() {
        String ip = socket.getInetAddress().getHostAddress();
        return ipPetugas.contains(ip)
                || (socket.getInetAddress().isLoopbackAddress() && ipPetugas.contains("127.0.0.1"));
    }

    private String proses(String baris) {
        String[] p = Protokol.pecah(baris);
        try {
            switch (p[0]) {
                // ----- boleh dari mana saja -----
                case "DAFTAR":
                    return manajer.teksBarang();
                case "STATUS":
                    return manajer.teksStatus();
                case "LAPORAN":
                    return manajer.teksLaporan();
                case "BLOKIR":
                    return manajer.teksBlokir();
                case "PETUGAS":
                    return petugas() ? "OK" : "BUKAN";
                case "PINJAMAN":
                    return pinjaman(p[1]);
                case "PINJAM":
                    return Aksi.pinjam(manajer, siaran, Protokol.bersihkan(p[1]), Protokol.bersihkan(p[2]), p[3], p[4]);
                case "KEMBALI":
                    return Aksi.kembali(manajer, siaran, p[1], p[2], p[3], p.length > 4 ? p[4] : "");
                case "LAPOR":
                    return Aksi.lapor(manajer, siaran, Protokol.bersihkan(p[1]), Protokol.bersihkan(p[2]), p[3], p[4]);
                default:
            }
            // ----- khusus IP petugas -----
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
            return Protokol.gabung("ERROR", "Format pesan salah: " + baris);
        }
    }

    private String pinjaman(String filter) {
        switch (filter) {
            case "AKTIF":
                return manajer.teksPinjaman(Peminjaman::masihAktif);
            case "CEK":
                return manajer.teksPinjaman(Peminjaman::perluDicek);
            case "HARIINI":
                return manajer.teksPinjaman(Peminjaman::hariIni);
            default:
                if (filter.startsWith("NIM:")) {
                    String nim = filter.substring(4);
                    return manajer.teksPinjaman(x -> x.getNim().equals(nim));
                }
                return Protokol.gabung("ERROR", "Filter tidak dikenal");
        }
    }
}