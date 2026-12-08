package labsync.jaringan;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * MODUL 6 (UDP): siaran status, stok, dan kabar ke semua Aplikasi Lab dan
 * Dashboard Petugas.
 *
 * Dipakai UDP MULTICAST (masih DatagramPacket, sama seperti Modul 6):
 * - Server mengirim SATU paket ke alamat grup 230.0.0.88, semua anggota grup
 * menerimanya.
 * - Server tidak perlu tahu ada berapa aplikasi yang sedang terbuka (tanpa
 * koneksi).
 * - Berbeda dengan broadcast biasa, banyak aplikasi di LAPTOP YANG SAMA bisa
 * ikut
 * mendengarkan port yang sama. Jadi demo di satu laptop tetap jalan.
 * - Kalau satu paket STOK hilang, 2 detik lagi dikirim yang baru.
 *
 * Setiap paket diawali kode sesi server ("kode~pesan"). Multicast terdengar
 * oleh semua perangkat
 * di WiFi yang sama, jadi kalau ada dua server LabSync di satu jaringan
 * (misalnya laptop teman),
 * aplikasi hanya memproses siaran dari server yang sedang ia sambungi lewat
 * TCP.
 */
public final class Siaran {

    /** Pemisah kode sesi dan isi pesan di setiap paket UDP. */
    private static final char PEMISAH_SESI = '~';

    /**
     * Kode sesi server yang sedang disambungi. null = belum tahu, semua siaran
     * diterima dulu.
     */
    private static volatile String sesiDiikuti = null;

    private Siaran() {
    }

    /**
     * Dipanggil aplikasi setiap kali menerima balasan STATUS lewat TCP.
     * Kolom terakhir STATUS adalah kode sesi server, siaran dari server lain
     * diabaikan.
     */
    public static void ikutiServer(String balasanStatus) {
        String[] p = Protokol.pecah(balasanStatus);
        if (p[0].equals("STATUS") && p.length > 6 && !p[6].isEmpty())
            sesiDiikuti = p[6];
    }

    /** Pengirim, dipakai oleh server. */
    public static class Pengirim {
        private final MulticastSocket socket;
        private final InetAddress grup;
        private final AtomicInteger idEvent = new AtomicInteger(0);
        private final String sesi;

        /** @param sesi kode unik server ini (lihat ManajerLab.getSesi) */
        public Pengirim(String sesi) throws IOException {
            this.sesi = sesi;
            socket = new MulticastSocket();
            socket.setTimeToLive(1); // cukup di jaringan lokal, tidak menyeberang router
            grup = InetAddress.getByName(Protokol.GRUP_MULTICAST);
        }

        /**
         * synchronized: dipanggil dari banyak thread HandlerKlien dan thread status.
         */
        public synchronized void kirim(String pesan) {
            byte[] data = (sesi + PEMISAH_SESI + pesan).getBytes(StandardCharsets.UTF_8); // panjang dalam BYTE
            DatagramPacket paket = new DatagramPacket(data, data.length, grup, Protokol.PORT_UDP);
            List<NetworkInterface> daftar = antarmukaJaringan();
            if (daftar.isEmpty()) {
                kirimSekali(paket);
                return;
            }
            // Kirim lewat setiap jaringan (WiFi, hotspot, LAN) supaya pasti sampai
            for (NetworkInterface ni : daftar) {
                try {
                    socket.setNetworkInterface(ni);
                    socket.send(paket);
                } catch (IOException ignored) {
                    // UDP memang tidak menjamin. Lanjut ke jaringan berikutnya.
                }
            }
        }

        private void kirimSekali(DatagramPacket paket) {
            try {
                socket.send(paket);
            } catch (IOException ignored) {
            }
        }

        /** EVENT|id|jenis|teks. Id dipakai penerima untuk membuang paket duplikat. */
        public void kirimEvent(String jenis, String teks) {
            kirim(Protokol.gabung("EVENT", idEvent.incrementAndGet(), jenis, Protokol.bersihkan(teks)));
        }
    }

    /**
     * Pendengar, dipakai oleh Aplikasi Lab dan Dashboard Petugas.
     * MODUL 3: menerima paket di thread terpisah karena receive() blocking.
     */
    public static void dengarkan(Consumer<String> penerima, String namaThread) throws IOException {
        MulticastSocket socket = new MulticastSocket(Protokol.PORT_UDP);
        InetSocketAddress grup = new InetSocketAddress(Protokol.GRUP_MULTICAST, Protokol.PORT_UDP);
        int bergabung = 0;
        for (NetworkInterface ni : antarmukaJaringan()) {
            try {
                socket.joinGroup(grup, ni);
                bergabung++;
            } catch (IOException ignored) {
            }
        }
        if (bergabung == 0) {
            socket.joinGroup(grup, null); // pakai jaringan bawaan sistem
        }

        Thread t = new Thread(() -> {
            byte[] buffer = new byte[2048];
            while (true) {
                try {
                    DatagramPacket paket = new DatagramPacket(buffer, buffer.length);
                    socket.receive(paket);
                    String isi = new String(paket.getData(), 0, paket.getLength(), StandardCharsets.UTF_8);
                    int batas = isi.indexOf(PEMISAH_SESI);
                    if (batas < 0)
                        continue; // bukan paket LabSync versi ini
                    String sesi = isi.substring(0, batas);
                    String target = sesiDiikuti;
                    if (target != null && !target.equals(sesi))
                        continue; // dari server LabSync lain di jaringan yang sama
                    penerima.accept(isi.substring(batas + 1));
                } catch (IOException e) {
                    System.err.println("[UDP] " + e.getMessage());
                }
            }
        }, namaThread);
        t.setDaemon(true);
        t.start();
    }

    /** Jaringan yang aktif, mendukung multicast, dan punya alamat IPv4. */
    static List<NetworkInterface> antarmukaJaringan() {
        List<NetworkInterface> hasil = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || !ni.supportsMulticast())
                    continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address) {
                        hasil.add(ni);
                        break;
                    }
                }
            }
        } catch (IOException ignored) {
        }
        return hasil;
    }
}