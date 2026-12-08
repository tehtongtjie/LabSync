package labsync.data;

import labsync.jaringan.Protokol;
import labsync.model.Barang;
import labsync.model.Peminjaman;
import labsync.model.Laporan;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MODUL 1 (Stream I/O): semua urusan baca dan tulis file.
 *
 *  inventaris.csv         daftar barang keempat lab (dibuat otomatis kalau belum ada)
 *  peminjaman.csv         semua transaksi pinjam (ditulis ulang setiap ada perubahan, dibaca saat server start)
 *  laporan.csv            laporan barang rusak / hilang
 *  blokir.csv             mahasiswa yang diblokir beserta alasannya
 *  riwayat.csv            catatan setiap kejadian (mode append, tidak pernah ditimpa)
 *  petugas_ip.txt         daftar IP komputer petugas (pengganti login)
 *  penutupan_<tanggal>.txt  laporan untuk petugas yang mengunci lab jam 17.00
 */
public class Penyimpanan {

    public static final String FILE_INVENTARIS = "inventaris.csv";
    private static final String FILE_PINJAMAN = "peminjaman.csv";
    private static final String FILE_LAPORAN = "laporan.csv";
    private static final String FILE_BLOKIR = "blokir.csv";
    private static final String FILE_RIWAYAT = "riwayat.csv";
    private static final String FILE_IP_PETUGAS = "petugas_ip.txt";

    // ---------------------------------------------------------------- inventaris
    public Map<String, Barang> bacaInventaris() throws IOException {
        if (!new File(FILE_INVENTARIS).exists()) {
            tulis(FILE_INVENTARIS, inventarisBawaan(), false);
            System.out.println("[FILE] " + FILE_INVENTARIS + " belum ada, dibuat dengan data contoh 4 lab.");
        }
        Map<String, Barang> hasil = new LinkedHashMap<>();
        for (String b : baca(FILE_INVENTARIS)) {
            if (b.isBlank() || b.startsWith("#")) continue;
            String[] k = b.split(",");
            Barang barang = new Barang(k[0].trim(), k[1].trim(), k[2].trim(), Integer.parseInt(k[3].trim()),
                    k[4].trim().toUpperCase(), Integer.parseInt(k[5].trim()));
            hasil.put(barang.getId(), barang);
        }
        return hasil;
    }

    /** Isi keempat lab hampir sama. Lab 2 (sistem tertanam) punya perlengkapan IoT lebih banyak. */
    private static List<String> inventarisBawaan() {
        List<String> baris = new ArrayList<>();
        baris.add("# lab,kode,nama,jumlah,kategori(PINJAM/TETAP),maks_jam");
        int[] komputer = {30, 25, 30, 40};
        for (int i = 0; i < 4; i++) {
            String lab = Protokol.LAB[i][0];
            boolean iot = lab.equals("L2");
            baris.add(lab + ",PC,Komputer," + komputer[i] + ",TETAP,0");
            baris.add(lab + ",KB,Keyboard," + komputer[i] + ",TETAP,0");
            baris.add(lab + ",MS,Mouse," + komputer[i] + ",TETAP,0");
            baris.add(lab + ",PRJ,Proyektor Portable," + (i == 3 ? 1 : 2) + ",PINJAM,4");
            baris.add(lab + ",HDP,Headphone," + (lab.equals("L4") ? 15 : 8) + ",PINJAM,3");
            baris.add(lab + ",IOT,Kit IoT (Arduino/ESP32)," + (iot ? 10 : 2) + ",PINJAM,4");
            baris.add(lab + ",SNS,Paket Sensor," + (iot ? 8 : 2) + ",PINJAM,4");
            baris.add(lab + ",CKR,Colokan Roll,4,PINJAM,8");
            baris.add(lab + ",HDMI,Kabel HDMI,3,PINJAM,4");
            baris.add(lab + ",BKU,Bangku Tambahan,10,PINJAM,8");
            baris.add(lab + ",SPD,Spidol Whiteboard,6,PINJAM,8");
            baris.add(lab + ",PTR,Pointer Presentasi,1,PINJAM,3");
        }
        return baris;
    }

    // ---------------------------------------------------------------- peminjaman
    public List<Peminjaman> bacaPeminjaman() throws IOException {
        List<Peminjaman> hasil = new ArrayList<>();
        if (!new File(FILE_PINJAMAN).exists()) return hasil;
        for (String b : baca(FILE_PINJAMAN)) if (!b.isBlank()) hasil.add(Peminjaman.dariCsv(b));
        return hasil;
    }

    public void simpanPeminjaman(Collection<Peminjaman> daftar) {
        List<String> baris = new ArrayList<>();
        for (Peminjaman p : daftar) baris.add(p.keCsv());
        tulisAman(FILE_PINJAMAN, baris, false);
    }

    // ---------------------------------------------------------------- laporan
    public List<Laporan> bacaLaporan() throws IOException {
        List<Laporan> hasil = new ArrayList<>();
        if (!new File(FILE_LAPORAN).exists()) return hasil;
        for (String b : baca(FILE_LAPORAN)) if (!b.isBlank()) hasil.add(Laporan.dariCsv(b));
        return hasil;
    }

    public void simpanLaporan(Collection<Laporan> daftar) {
        List<String> baris = new ArrayList<>();
        for (Laporan l : daftar) baris.add(l.keCsv());
        tulisAman(FILE_LAPORAN, baris, false);
    }

    // ---------------------------------------------------------------- blokir
    public Map<String, String> bacaBlokir() throws IOException {
        Map<String, String> hasil = new LinkedHashMap<>();
        if (!new File(FILE_BLOKIR).exists()) return hasil;
        for (String b : baca(FILE_BLOKIR)) {
            int koma = b.indexOf(',');
            if (koma > 0) hasil.put(b.substring(0, koma), b.substring(koma + 1));
        }
        return hasil;
    }

    public void simpanBlokir(Map<String, String> blokir) {
        List<String> baris = new ArrayList<>();
        for (Map.Entry<String, String> e : blokir.entrySet()) baris.add(e.getKey() + "," + e.getValue());
        tulisAman(FILE_BLOKIR, baris, false);
    }

    // ---------------------------------------------------------------- riwayat
    public void catat(String aksi, String... detail) {
        String baris = LocalDateTime.now().withNano(0) + "," + aksi + "," + String.join(",", detail);
        tulisAman(FILE_RIWAYAT, List.of(baris), true);
    }

    // ---------------------------------------------------------------- IP petugas
    public Set<String> bacaIpPetugas() {
        Set<String> hasil = new LinkedHashSet<>();
        try {
            if (!new File(FILE_IP_PETUGAS).exists()) {
                tulis(FILE_IP_PETUGAS, List.of(
                        "# Daftar IP komputer petugas (satu IP per baris). Pengganti login.",
                        "# Tambahkan IP komputer di ruang prodi di bawah ini.",
                        "127.0.0.1"), false);
            }
            for (String b : baca(FILE_IP_PETUGAS)) {
                b = b.trim();
                if (!b.isEmpty() && !b.startsWith("#")) hasil.add(b);
            }
        } catch (IOException e) {
            System.err.println("[FILE] Gagal membaca " + FILE_IP_PETUGAS + ": " + e.getMessage());
        }
        return hasil;
    }

    // ---------------------------------------------------------------- penutupan
    public String tulisPenutupan(List<String> isi) {
        String nama = "penutupan_" + LocalDateTime.now().toLocalDate() + ".txt";
        tulisAman(nama, isi, false);
        return nama;
    }

    // ---------------------------------------------------------------- dasar
    private static List<String> baca(String file) throws IOException {
        List<String> hasil = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String b;
            while ((b = in.readLine()) != null) hasil.add(b);
        }
        return hasil;
    }

    private static void tulis(String file, List<String> isi, boolean append) throws IOException {
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(file, append), StandardCharsets.UTF_8))) {
            for (String b : isi) {
                out.write(b);
                out.newLine();
            }
        }
    }

    private static void tulisAman(String file, List<String> isi, boolean append) {
        try {
            tulis(file, isi, append);
        } catch (IOException e) {
            System.err.println("[FILE] Gagal menulis " + file + ": " + e.getMessage());
        }
    }
}
