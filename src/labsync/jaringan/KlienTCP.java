package labsync.jaringan;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

// modul 5 (TCP sisi client), dipakai bersama oleh AplikasiLab, PetugasApp, UjiRebutan, dan ArenaRebutan
// setiap permintaan mengirim satu baris lalu menunggu satu baris balasan
// kalau koneksi terputus, misalnya karena server di-restart, kelas ini menyambung ulang sendiri
public class KlienTCP {

    private final String host;
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    // pesan yang dikirim ulang otomatis setiap selesai menyambung ulang
    // saat ini tidak dipakai oleh aplikasi mana pun, sisa dari versi sebelumnya
    private String pesanLogin;

    // koneksi belum dibuka di sini, baru dibuka saat permintaan pertama dikirim
    public KlienTCP(String host) {
        this.host = host;
    }

    public void setPesanLogin(String pesanLogin) {
        this.pesanLogin = pesanLogin;
    }

    // membuka koneksi ke server
    private void sambung() throws IOException {
        socket = new Socket();
        // batas waktu menyambung 3 detik supaya aplikasi tidak menunggu terlalu lama
        // kalau server mati
        socket.connect(new InetSocketAddress(host, Protokol.PORT_TCP), 3000);
        socket.setSoTimeout(5000); // batas menunggu balasan 5 detik, jangan menunggu selamanya
        // semua teks memakai UTF-8, parameter true pada PrintWriter berarti setiap
        // println langsung dikirim
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        if (pesanLogin != null) {
            out.println(pesanLogin);
            in.readLine();
        }
    }

    // mengirim satu pesan lalu mengembalikan balasan server
    // dibuat synchronized karena setiap tombol GUI mengirim permintaan dari thread
    // terpisah,
    // tanpa ini dua klik cepat bisa menulis ke socket yang sama bersamaan dan
    // balasannya tertukar
    public synchronized String kirim(String pesan) {
        // dicoba paling banyak dua kali, percobaan kedua dengan koneksi baru
        for (int percobaan = 1; percobaan <= 2; percobaan++) {
            try {
                if (socket == null || socket.isClosed()) {
                    sambung();
                }
                out.println(pesan);
                String balasan = in.readLine();
                // readLine() bernilai null berarti server sudah menutup koneksi
                if (balasan == null) {
                    throw new IOException("Server menutup koneksi");
                }
                return balasan;
            } catch (IOException e) {
                // koneksi lama ditutup supaya percobaan berikutnya membuka koneksi baru
                tutup();
                if (percobaan == 2) {
                    // aplikasi tidak error, cukup menerima balasan ERROR yang bisa ditampilkan ke
                    // pengguna
                    return Protokol.gabung("ERROR", "Server " + host + " tidak bisa dihubungi");
                }
            }
        }
        return Protokol.gabung("ERROR", "Tidak diketahui");
    }

    // menutup koneksi, koneksi baru akan dibuka otomatis pada permintaan berikutnya
    public synchronized void tutup() {
        try {
            if (socket != null)
                socket.close();
        } catch (IOException ignored) {
        }
        socket = null;
    }
}