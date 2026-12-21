package labsync.data;

import labsync.jaringan.Protokol;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

// modul 2 (URL dan URLConnection) dan modul 1 (stream I/O)
// mengunduh daftar inventaris keempat lab dari internet, lalu menyimpannya sebagai inventaris.csv
// idenya, petugas lab cukup mengubah isi Google Sheets, lalu saat server menyala daftar barang terbaru ikut terunduh
// kalau internet mati, server tetap memakai inventaris.csv terakhir yang tersimpan
// alamat URL ditulis di file sumber_inventaris.txt (satu baris), kalau kosong langkah ini dilewati
// format CSV yang diharapkan: lab,kode,nama,jumlah,kategori,maks_jam (baris judul boleh ada)
public final class SumberInventaris {

    private static final String FILE_URL = "sumber_inventaris.txt";
    private static final String FILE_ALAT = Penyimpanan.FILE_INVENTARIS;

    // kelas ini hanya berisi method static, jadi tidak perlu dibuat objeknya
    private SumberInventaris() {
    }

    // dipanggil sekali saat server menyala, sebelum inventaris dibaca
    public static void sinkronkan() {
        String alamat = bacaAlamat();
        if (alamat == null) {
            System.out.println("[URL] sumber_inventaris.txt kosong, inventaris diambil dari " + FILE_ALAT + " lokal.");
            return;
        }
        try {
            List<String> baris = unduh(alamat);
            List<String> valid = new ArrayList<>();
            // baris pertama berisi keterangan asal data, ditulis sebagai komentar
            valid.add("# diunduh dari " + alamat);
            for (String b : baris) {
                String[] k = b.split(",");
                // lewati baris judul atau baris rusak: lab harus L1 sampai L4, kategori harus
                // PINJAM atau TETAP,
                // serta jumlah dan maks_jam harus angka
                if (k.length >= 6 && Protokol.labValid(k[0].trim()) && k[3].trim().matches("\\d+")
                        && k[4].trim().toUpperCase().matches("PINJAM|TETAP") && k[5].trim().matches("\\d+")) {
                    valid.add(k[0].trim() + "," + k[1].trim() + "," + k[2].trim() + "," + k[3].trim() + ","
                            + k[4].trim().toUpperCase() + "," + k[5].trim());
                }
            }
            // kalau isinya hanya baris keterangan, berarti tidak ada data yang benar
            // file lama sengaja tidak ditimpa supaya inventaris tidak hilang
            if (valid.size() == 1) {
                System.out.println(
                        "[URL] Data dari internet kosong atau formatnya salah, pakai " + FILE_ALAT + " lokal.");
                return;
            }
            simpan(valid);
            System.out.println("[URL] Inventaris diperbarui dari internet (" + (valid.size() - 1) + " jenis barang).");
        } catch (IOException e) {
            System.out.println(
                    "[URL] Gagal mengunduh inventaris (" + e.getMessage() + "), pakai " + FILE_ALAT + " lokal.");
        }
    }

    // mengunduh isi alamat URL lalu mengembalikannya per baris
    private static List<String> unduh(String alamat) throws IOException {
        HttpURLConnection koneksi = (HttpURLConnection) URI.create(alamat).toURL().openConnection();
        // batas waktu 4 detik supaya server tidak lama tertahan kalau internet lambat
        koneksi.setConnectTimeout(4000);
        koneksi.setReadTimeout(4000);
        koneksi.setInstanceFollowRedirects(true); // link Google Sheets biasanya dialihkan ke alamat lain dulu
        int kode = koneksi.getResponseCode();
        // selain kode 200 (OK) dianggap gagal
        if (kode != 200)
            throw new IOException("HTTP " + kode);

        List<String> hasil = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(koneksi.getInputStream(), StandardCharsets.UTF_8))) {
            String baris;
            while ((baris = in.readLine()) != null)
                hasil.add(baris);
        } finally {
            // koneksi selalu ditutup, baik berhasil maupun gagal
            koneksi.disconnect();
        }
        return hasil;
    }

    // menimpa inventaris.csv dengan data hasil unduhan, parameter false berarti
    // bukan mode append
    private static void simpan(List<String> baris) throws IOException {
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(FILE_ALAT, false), StandardCharsets.UTF_8))) {
            for (String b : baris) {
                out.write(b);
                out.newLine();
            }
        }
    }

    // membaca alamat URL dari sumber_inventaris.txt, baris kosong dan baris
    // berawalan # dilewati
    // kalau filenya belum ada, file baru dibuat berisi petunjuk cara mengisinya
    private static String bacaAlamat() {
        File f = new File(FILE_URL);
        try {
            if (!f.exists()) {
                try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                        new FileOutputStream(f), StandardCharsets.UTF_8))) {
                    out.write(
                            "# Tempel link CSV Google Sheets (File > Share > Publish to web > CSV) di baris bawah ini.");
                    out.newLine();
                    out.write("# Kosongkan kalau ingin memakai inventaris.csv lokal saja.");
                    out.newLine();
                }
                return null;
            }
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                String baris;
                while ((baris = in.readLine()) != null) {
                    baris = baris.trim();
                    // baris pertama yang bukan komentar dianggap sebagai alamat URL
                    if (!baris.isEmpty() && !baris.startsWith("#"))
                        return baris;
                }
            }
        } catch (IOException e) {
            System.out.println("[URL] Tidak bisa membaca " + FILE_URL + ": " + e.getMessage());
        }
        return null;
    }
}