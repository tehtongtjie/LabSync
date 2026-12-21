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

// modul 6 (UDP), menyiarkan status lab, stok, dan kabar kejadian ke semua AplikasiLab dan PetugasApp
// kami memakai UDP multicast, tetap dengan DatagramPacket seperti di modul 6, alasannya:
//   1. server cukup mengirim satu paket ke grup 230.0.0.88 dan semua anggota grup menerimanya,
//      tanpa perlu tahu berapa aplikasi yang sedang terbuka
//   2. tidak seperti broadcast biasa, beberapa aplikasi di satu laptop bisa mendengarkan port yang sama,
//      jadi demo di satu laptop tetap berjalan
//   3. paket STOK dikirim ulang tiap 2 detik, jadi satu paket yang hilang tidak jadi masalah
// setiap paket diawali kode sesi server dengan format kode~pesan
// multicast diterima semua perangkat di WiFi yang sama, sehingga kalau ada dua server LabSync
// di jaringan itu, aplikasi hanya memproses siaran dari server yang sedang ia sambungi lewat TCP
public final class Siaran {

    // pemisah antara kode sesi dan isi pesan di setiap paket UDP
    private static final char PEMISAH_SESI = '~';

    // kode sesi server yang sedang disambungi, selama masih null semua siaran
    // diterima
    // volatile karena diisi dari thread GUI dan dibaca dari thread penerima UDP
    private static volatile String sesiDiikuti = null;

    // kelas ini hanya berisi method static dan kelas dalam, jadi tidak perlu dibuat
    // objeknya
    private Siaran() {
    }

    // dipanggil setiap aplikasi menerima balasan STATUS lewat TCP
    // kolom terakhir STATUS adalah kode sesi server, dan siaran dari server lain
    // akan diabaikan
    public static void ikutiServer(String balasanStatus) {
        String[] p = Protokol.pecah(balasanStatus);
        if (p[0].equals("STATUS") && p.length > 6 && !p[6].isEmpty())
            sesiDiikuti = p[6];
    }

    // bagian pengirim siaran, dipakai oleh server
    public static class Pengirim {
        private final MulticastSocket socket;
        private final InetAddress grup;
        // nomor urut kabar, AtomicInteger supaya tetap unik walaupun dipanggil dari
        // banyak thread
        private final AtomicInteger idEvent = new AtomicInteger(0);
        private final String sesi;

        // sesi adalah kode unik server ini, diambil dari ManajerLab.getSesi()
        public Pengirim(String sesi) throws IOException {
            this.sesi = sesi;
            socket = new MulticastSocket();
            socket.setTimeToLive(1); // cukup di jaringan lokal, paket tidak menyeberang router
            grup = InetAddress.getByName(Protokol.GRUP_MULTICAST);
        }

        // mengirim satu pesan ke semua anggota grup
        // dibuat synchronized karena dipanggil dari banyak thread HandlerKlien
        // sekaligus thread penjadwal,
        // dan di dalamnya jaringan pengirim pada socket diganti-ganti, jadi tidak boleh
        // dipakai dua thread bersamaan
        public synchronized void kirim(String pesan) {
            // panjang paket dihitung dalam byte, bukan jumlah huruf, karena satu huruf
            // UTF-8 bisa lebih dari satu byte
            byte[] data = (sesi + PEMISAH_SESI + pesan).getBytes(StandardCharsets.UTF_8);
            DatagramPacket paket = new DatagramPacket(data, data.length, grup, Protokol.PORT_UDP);
            List<NetworkInterface> daftar = antarmukaJaringan();
            // kalau tidak ada jaringan yang cocok, paket dikirim lewat jaringan bawaan
            // sistem
            if (daftar.isEmpty()) {
                kirimSekali(paket);
                return;
            }
            // paket dikirim lewat setiap jaringan yang aktif (WiFi, hotspot, LAN) supaya
            // pasti sampai
            // akibatnya penerima bisa mendapat paket yang sama lebih dari sekali, karena
            // itu kabar punya id
            for (NetworkInterface ni : daftar) {
                try {
                    socket.setNetworkInterface(ni);
                    socket.send(paket);
                } catch (IOException ignored) {
                    // UDP memang tidak menjamin paket sampai, lanjut ke jaringan berikutnya
                }
            }
        }

        // mengirim paket lewat jaringan bawaan, kalau gagal cukup dibiarkan karena
        // status dikirim ulang 2 detik lagi
        private void kirimSekali(DatagramPacket paket) {
            try {
                socket.send(paket);
            } catch (IOException ignored) {
            }
        }

        // mengirim kabar kejadian dengan format EVENT|id|jenis|teks
        // id dipakai penerima untuk membuang paket kabar yang datang dua kali
        public void kirimEvent(String jenis, String teks) {
            kirim(Protokol.gabung("EVENT", idEvent.incrementAndGet(), jenis, Protokol.bersihkan(teks)));
        }
    }

    // bagian pendengar siaran, dipakai AplikasiLab dan PetugasApp
    // modul 3: paket diterima di thread terpisah karena receive() bersifat blocking
    // socket sengaja tidak ditutup karena dipakai terus oleh thread penerima selama
    // aplikasi menyala,
    // socket ikut tertutup saat aplikasi ditutup karena thread-nya daemon
    @SuppressWarnings("resource")
    public static void dengarkan(Consumer<String> penerima, String namaThread) throws IOException {
        MulticastSocket socket = new MulticastSocket(Protokol.PORT_UDP);
        InetSocketAddress grup = new InetSocketAddress(Protokol.GRUP_MULTICAST, Protokol.PORT_UDP);
        // bergabung ke grup multicast di setiap jaringan yang aktif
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
            // buffer 2048 byte sudah cukup untuk paket STOK dari keempat lab
            byte[] buffer = new byte[2048];
            while (true) {
                try {
                    DatagramPacket paket = new DatagramPacket(buffer, buffer.length);
                    // receive() berhenti di sini sampai ada paket yang masuk
                    socket.receive(paket);
                    // hanya byte sepanjang paket yang diubah ke teks, sisa buffer diabaikan
                    String isi = new String(paket.getData(), 0, paket.getLength(), StandardCharsets.UTF_8);
                    int batas = isi.indexOf(PEMISAH_SESI);
                    if (batas < 0)
                        continue; // bukan paket LabSync versi ini
                    String sesi = isi.substring(0, batas);
                    String target = sesiDiikuti;
                    if (target != null && !target.equals(sesi))
                        continue; // dari server LabSync lain di jaringan yang sama
                    // isi pesan tanpa kode sesi diteruskan ke aplikasi
                    penerima.accept(isi.substring(batas + 1));
                } catch (IOException e) {
                    System.err.println("[UDP] " + e.getMessage());
                }
            }
        }, namaThread);
        // daemon supaya thread ini ikut berhenti saat aplikasi ditutup
        t.setDaemon(true);
        t.start();
    }

    // mencari jaringan yang aktif, mendukung multicast, dan punya alamat IPv4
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