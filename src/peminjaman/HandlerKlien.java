package peminjaman;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * MODUL 3 + 5: satu objek HandlerKlien melayani SATU koneksi (mahasiswa atau petugas)
 * di thread-nya sendiri, jadi banyak aplikasi bisa dilayani bersamaan.
 */
public class HandlerKlien implements Runnable {

    private final Socket socket;
    private final ManajerPeminjaman manajer;
    private final Siaran.Pengirim siaran;
    private final String alasanTutup;   // null = lab buka

    public HandlerKlien(Socket socket, ManajerPeminjaman manajer, Siaran.Pengirim siaran, String alasanTutup) {
        this.socket = socket;
        this.manajer = manajer;
        this.siaran = siaran;
        this.alasanTutup = alasanTutup;
    }

    @Override
    public void run() {
        try (Socket s = socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true)) {

            String baris;
            // readLine() = null kalau client menutup koneksi. Server tidak ikut mati
            // (beda dengan TCPEchoServer di praktikum yang memakai Scanner.nextLine()).
            while ((baris = in.readLine()) != null) {
                out.println(proses(baris.trim()));
            }
        } catch (IOException e) {
            // client putus tiba-tiba, thread ini selesai, server tetap jalan
        }
    }

    private String proses(String baris) {
        String[] p = Protokol.pecah(baris);
        try {
            switch (p[0]) {
                case "DAFTAR":
                    return manajer.teksDaftarAlat();
                case "PINJAM":
                    return pinjam(Protokol.bersihkan(p[1]), Protokol.bersihkan(p[2]), p[3]);
                case "KEMBALI":
                    return kembali(p[1]);
                case "SAYA":
                    return manajer.teksPinjaman(p[1]);
                case "AKTIF":
                    return manajer.teksPinjaman(null);
                default:
                    return Protokol.gabung("ERROR", "Perintah tidak dikenal: " + p[0]);
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            return Protokol.gabung("ERROR", "Format pesan salah: " + baris);
        }
    }

    private String pinjam(String nim, String nama, String kode) {
        if (alasanTutup != null) {
            return Protokol.gabung("DITOLAK", "Lab tutup: " + alasanTutup);
        }
        if (nim.isEmpty() || nama.isEmpty()) {
            return Protokol.gabung("DITOLAK", "NIM dan nama wajib diisi");
        }
        String balasan = manajer.pinjam(nim, nama, kode);
        if (balasan.startsWith("OK")) {
            String id = Protokol.pecah(balasan)[1];
            System.out.println("[PINJAM] " + id + " " + nama + " (" + nim + ") meminjam " + manajer.namaAlat(kode));
            siaran.kirim(manajer.teksStok());   // langsung kabari semua, tidak menunggu 2 detik
            siaran.kirimEvent(nama + " meminjam " + manajer.namaAlat(kode) + " (" + id + ")");
        }
        return balasan;
    }

    private String kembali(String id) {
        Peminjaman p = manajer.cari(id);
        String balasan = manajer.kembalikan(id);
        if (balasan.startsWith("OK") && p != null) {
            System.out.println("[KEMBALI] " + id + " " + p.getNama() + " mengembalikan " + manajer.namaAlat(p.getKodeAlat()));
            siaran.kirim(manajer.teksStok());
            siaran.kirimEvent(p.getNama() + " mengembalikan " + manajer.namaAlat(p.getKodeAlat()) + " (" + id + ")");
        }
        return balasan;
    }
}
