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

/**
 * MODUL 2 (URL & URLConnection) + MODUL 1 (Stream I/O):
 * mengunduh daftar inventaris keempat lab dari internet, lalu menyimpannya sebagai file cadangan inventaris.csv.
 *
 * Ide: petugas lab cukup mengubah Google Sheets. Saat server menyala, daftar alat terbaru
 * diunduh. Kalau internet mati, server memakai inventaris.csv terakhir yang tersimpan.
 *
 * Alamat URL ditulis di file sumber_inventaris.txt (satu baris). Kalau kosong, langkah ini dilewati.
 * Format CSV yang diharapkan: lab,kode,nama,jumlah,kategori,maks_jam (baris judul boleh ada).
 */
public final class SumberInventaris {

    private static final String FILE_URL = "sumber_inventaris.txt";
    private static final String FILE_ALAT = Penyimpanan.FILE_INVENTARIS;

    private SumberInventaris() {
    }

    public static void sinkronkan() {
        String alamat = bacaAlamat();
        if (alamat == null) {
            System.out.println("[URL] sumber_inventaris.txt kosong, inventaris diambil dari " + FILE_ALAT + " lokal.");
            return;
        }
        try {
            List<String> baris = unduh(alamat);
            List<String> valid = new ArrayList<>();
            valid.add("# diunduh dari " + alamat);
            for (String b : baris) {
                String[] k = b.split(",");
                // Lewati baris judul atau baris rusak: lab harus L1-L4, jumlah dan maks_jam harus angka
                if (k.length >= 6 && Protokol.labValid(k[0].trim()) && k[3].trim().matches("\\d+")
                        && k[4].trim().toUpperCase().matches("PINJAM|TETAP") && k[5].trim().matches("\\d+")) {
                    valid.add(k[0].trim() + "," + k[1].trim() + "," + k[2].trim() + "," + k[3].trim() + ","
                            + k[4].trim().toUpperCase() + "," + k[5].trim());
                }
            }
            if (valid.size() == 1) {
                System.out.println("[URL] Data dari internet kosong atau formatnya salah, pakai " + FILE_ALAT + " lokal.");
                return;
            }
            simpan(valid);
            System.out.println("[URL] Inventaris diperbarui dari internet (" + (valid.size() - 1) + " jenis barang).");
        } catch (IOException e) {
            System.out.println("[URL] Gagal mengunduh inventaris (" + e.getMessage() + "), pakai " + FILE_ALAT + " lokal.");
        }
    }

    private static List<String> unduh(String alamat) throws IOException {
        HttpURLConnection koneksi = (HttpURLConnection) URI.create(alamat).toURL().openConnection();
        koneksi.setConnectTimeout(4000);
        koneksi.setReadTimeout(4000);
        koneksi.setInstanceFollowRedirects(true);   // link Google Sheets biasanya redirect
        int kode = koneksi.getResponseCode();
        if (kode != 200) throw new IOException("HTTP " + kode);

        List<String> hasil = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(koneksi.getInputStream(), StandardCharsets.UTF_8))) {
            String baris;
            while ((baris = in.readLine()) != null) hasil.add(baris);
        } finally {
            koneksi.disconnect();
        }
        return hasil;
    }

    private static void simpan(List<String> baris) throws IOException {
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(FILE_ALAT, false), StandardCharsets.UTF_8))) {
            for (String b : baris) {
                out.write(b);
                out.newLine();
            }
        }
    }

    private static String bacaAlamat() {
        File f = new File(FILE_URL);
        try {
            if (!f.exists()) {
                try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                        new FileOutputStream(f), StandardCharsets.UTF_8))) {
                    out.write("# Tempel link CSV Google Sheets (File > Share > Publish to web > CSV) di baris bawah ini.");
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
                    if (!baris.isEmpty() && !baris.startsWith("#")) return baris;
                }
            }
        } catch (IOException e) {
            System.out.println("[URL] Tidak bisa membaca " + FILE_URL + ": " + e.getMessage());
        }
        return null;
    }
}
