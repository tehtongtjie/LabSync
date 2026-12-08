package labsync.jaringan;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * MODUL 5 (TCP, sisi client): dipakai bersama oleh MahasiswaApp, PetugasApp, dan UjiRebutan.
 * Satu permintaan = kirim satu baris, lalu tunggu satu baris balasan.
 * Kalau koneksi putus (misalnya server di-restart), otomatis konek ulang.
 */
public class KlienTCP {

    private final String host;
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String pesanLogin;   // dikirim ulang otomatis setelah konek ulang

    public KlienTCP(String host) {
        this.host = host;
    }

    public void setPesanLogin(String pesanLogin) {
        this.pesanLogin = pesanLogin;
    }

    private void sambung() throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, Protokol.PORT_TCP), 3000);
        socket.setSoTimeout(5000);   // jangan menunggu balasan selamanya
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        if (pesanLogin != null) {
            out.println(pesanLogin);
            in.readLine();
        }
    }

    /**
     * synchronized: tombol GUI menjalankan permintaan di thread terpisah,
     * jadi dua klik cepat tidak boleh memakai socket yang sama bersamaan.
     */
    public synchronized String kirim(String pesan) {
        for (int percobaan = 1; percobaan <= 2; percobaan++) {
            try {
                if (socket == null || socket.isClosed()) {
                    sambung();
                }
                out.println(pesan);
                String balasan = in.readLine();
                if (balasan == null) {
                    throw new IOException("Server menutup koneksi");
                }
                return balasan;
            } catch (IOException e) {
                tutup();
                if (percobaan == 2) {
                    return Protokol.gabung("ERROR", "Server " + host + " tidak bisa dihubungi");
                }
            }
        }
        return Protokol.gabung("ERROR", "Tidak diketahui");
    }

    public synchronized void tutup() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {
        }
        socket = null;
    }
}
