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

// modul 1 (stream I/O), semua urusan baca dan tulis file ada di kelas ini
// file yang dipakai, semuanya berada di folder LabSync:
//   inventaris.csv            daftar barang keempat lab (dibuat otomatis kalau belum ada)
//   peminjaman.csv            semua transaksi pinjam (ditulis ulang tiap ada perubahan, dibaca saat server menyala)
//   laporan.csv               laporan barang rusak atau hilang
//   blokir.csv                mahasiswa yang diblokir beserta alasannya
//   riwayat.csv               catatan setiap kejadian (mode append, tidak pernah ditimpa)
//   petugas_ip.txt            daftar IP komputer petugas (pengganti login)
//   penutupan_<tanggal>.txt   laporan untuk petugas yang mengunci lab saat jam tutup
// method di kelas ini tidak synchronized sendiri, karena selalu dipanggil dari method ManajerLab yang sudah synchronized
public class Penyimpanan {

    public static final String FILE_INVENTARIS = "inventaris.csv";
    private static final String FILE_PINJAMAN = "peminjaman.csv";
    private static final String FILE_LAPORAN = "laporan.csv";
    private static final String FILE_BLOKIR = "blokir.csv";
    private static final String FILE_RIWAYAT = "riwayat.csv";
    private static final String FILE_IP_PETUGAS = "petugas_ip.txt";

    // ---------------------------------------------------------------- inventaris

    // membaca inventaris.csv menjadi map dengan id barang sebagai kunci
    // kalau filenya belum ada, dibuat dulu dengan data bawaan
    public Map<String, Barang> bacaInventaris() throws IOException {
        if (!new File(FILE_INVENTARIS).exists()) {
            tulis(FILE_INVENTARIS, inventarisBawaan(), false);
            System.out.println("[FILE] " + FILE_INVENTARIS + " belum ada, dibuat dengan data contoh 4 lab.");
        }
        Map<String, Barang> hasil = new LinkedHashMap<>();
        for (String b : baca(FILE_INVENTARIS)) {
            // baris kosong dan baris komentar dilewati
            if (b.isBlank() || b.startsWith("#"))
                continue;
            // urutan kolom: lab,kode,nama,jumlah,kategori,maks_jam
            String[] k = b.split(",");
            Barang barang = new Barang(k[0].trim(), k[1].trim(), k[2].trim(), Integer.parseInt(k[3].trim()),
                    k[4].trim().toUpperCase(), Integer.parseInt(k[5].trim()));
            hasil.put(barang.getId(), barang);
        }
        return hasil;
    }

    // inventaris bawaan saat inventaris.csv belum ada, isinya mengikuti barang yang
    // memang ada di lab prodi,
    // yaitu LCD proyektor (satu per lab), headphone, dan kabel HDMI
    // komputer, keyboard, dan mouse dicatat dengan kategori TETAP karena tidak
    // boleh dibawa
    private static List<String> inventarisBawaan() {
        List<String> baris = new ArrayList<>();
        baris.add("# lab,kode,nama,jumlah,kategori(PINJAM/TETAP),maks_jam");
        // jumlah komputer dan headphone di Lab 1 sampai Lab 4, sesuai urutan
        int[] komputer = { 30, 25, 30, 40 };
        int[] headphone = { 10, 10, 10, 15 };
        for (int i = 0; i < 4; i++) {
            String lab = Protokol.LAB[i][0];
            baris.add(lab + ",PC,Komputer," + komputer[i] + ",TETAP,0");
            baris.add(lab + ",KB,Keyboard," + komputer[i] + ",TETAP,0");
            baris.add(lab + ",MS,Mouse," + komputer[i] + ",TETAP,0");
            baris.add(lab + ",LCD,LCD Proyektor,1,PINJAM,4");
            baris.add(lab + ",HDP,Headphone," + headphone[i] + ",PINJAM,3");
            baris.add(lab + ",HDMI,Kabel HDMI,2,PINJAM,4");
        }
        return baris;
    }

    // ---------------------------------------------------------------- peminjaman

    // membaca semua pinjaman dari file, dipakai saat server menyala untuk
    // memulihkan data
    public List<Peminjaman> bacaPeminjaman() throws IOException {
        List<Peminjaman> hasil = new ArrayList<>();
        if (!new File(FILE_PINJAMAN).exists())
            return hasil;
        for (String b : baca(FILE_PINJAMAN))
            if (!b.isBlank())
                hasil.add(Peminjaman.dariCsv(b));
        return hasil;
    }

    // menulis ulang seluruh isi peminjaman.csv setiap ada perubahan
    // cara ini lebih sederhana daripada mengubah satu baris di tengah file
    public void simpanPeminjaman(Collection<Peminjaman> daftar) {
        List<String> baris = new ArrayList<>();
        for (Peminjaman p : daftar)
            baris.add(p.keCsv());
        tulisAman(FILE_PINJAMAN, baris, false);
    }

    // ---------------------------------------------------------------- laporan

    public List<Laporan> bacaLaporan() throws IOException {
        List<Laporan> hasil = new ArrayList<>();
        if (!new File(FILE_LAPORAN).exists())
            return hasil;
        for (String b : baca(FILE_LAPORAN))
            if (!b.isBlank())
                hasil.add(Laporan.dariCsv(b));
        return hasil;
    }

    // sama seperti peminjaman, seluruh isi laporan.csv ditulis ulang setiap ada
    // perubahan
    public void simpanLaporan(Collection<Laporan> daftar) {
        List<String> baris = new ArrayList<>();
        for (Laporan l : daftar)
            baris.add(l.keCsv());
        tulisAman(FILE_LAPORAN, baris, false);
    }

    // ---------------------------------------------------------------- blokir

    // membaca blokir.csv, bagian sebelum koma pertama adalah nim, sisanya alasan
    // dan waktu blokir
    public Map<String, String> bacaBlokir() throws IOException {
        Map<String, String> hasil = new LinkedHashMap<>();
        if (!new File(FILE_BLOKIR).exists())
            return hasil;
        for (String b : baca(FILE_BLOKIR)) {
            int koma = b.indexOf(',');
            if (koma > 0)
                hasil.put(b.substring(0, koma), b.substring(koma + 1));
        }
        return hasil;
    }

    public void simpanBlokir(Map<String, String> blokir) {
        List<String> baris = new ArrayList<>();
        for (Map.Entry<String, String> e : blokir.entrySet())
            baris.add(e.getKey() + "," + e.getValue());
        tulisAman(FILE_BLOKIR, baris, false);
    }

    // ---------------------------------------------------------------- riwayat

    // menambahkan satu baris ke riwayat.csv berisi waktu, jenis aksi, dan detailnya
    // memakai mode append (true) supaya catatan lama tidak pernah terhapus
    public void catat(String aksi, String... detail) {
        String baris = LocalDateTime.now().withNano(0) + "," + aksi + "," + String.join(",", detail);
        tulisAman(FILE_RIWAYAT, List.of(baris), true);
    }

    // ---------------------------------------------------------------- IP petugas

    // membaca daftar IP petugas, baris kosong dan komentar dilewati
    // kalau filenya belum ada, dibuat dengan isi 127.0.0.1 supaya laptop server
    // sendiri langsung dianggap petugas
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
                if (!b.isEmpty() && !b.startsWith("#"))
                    hasil.add(b);
            }
        } catch (IOException e) {
            System.err.println("[FILE] Gagal membaca " + FILE_IP_PETUGAS + ": " + e.getMessage());
        }
        return hasil;
    }

    // ---------------------------------------------------------------- penutupan

    // menulis laporan penutupan ke file dengan nama sesuai tanggal hari ini,
    // misalnya penutupan_2026-12-22.txt
    // kalau penutupan dijalankan dua kali di hari yang sama, file sebelumnya
    // ditimpa
    public String tulisPenutupan(List<String> isi) {
        String nama = "penutupan_" + LocalDateTime.now().toLocalDate() + ".txt";
        tulisAman(nama, isi, false);
        return nama;
    }

    // ---------------------------------------------------------------- dasar

    // membaca seluruh isi file per baris dengan encoding UTF-8
    private static List<String> baca(String file) throws IOException {
        List<String> hasil = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String b;
            while ((b = in.readLine()) != null)
                hasil.add(b);
        }
        return hasil;
    }

    // menulis daftar baris ke file, append true untuk menambah di akhir file dan
    // false untuk menimpa
    // susunannya FileOutputStream (byte) lalu OutputStreamWriter (byte ke karakter
    // UTF-8) lalu BufferedWriter
    private static void tulis(String file, List<String> isi, boolean append) throws IOException {
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(file, append), StandardCharsets.UTF_8))) {
            for (String b : isi) {
                out.write(b);
                out.newLine();
            }
        }
    }

    // sama seperti tulis(), tetapi kesalahannya cukup dicetak supaya server tidak
    // berhenti hanya karena gagal menulis file
    private static void tulisAman(String file, List<String> isi, boolean append) {
        try {
            tulis(file, isi, append);
        } catch (IOException e) {
            System.err.println("[FILE] Gagal menulis " + file + ": " + e.getMessage());
        }
    }
}