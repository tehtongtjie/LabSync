package labsync.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

// modul 2 (URL dan URLConnection), mengecek ke internet apakah hari ini hari libur
// kalau libur, lab dianggap tutup dan semua peminjaman ditolak
// API publik yang dipakai mengembalikan JSON seperti:
//   {"date":"2026-12-25","is_holiday":true,"is_national_holiday":true,"holiday_list":["Hari Raya Natal"]}
// kalau internet mati atau API tidak bisa diakses, lab dianggap buka supaya peminjaman tetap bisa dipakai
public class CekHariLibur {

    // dua alamat API, kalau alamat pertama gagal dicoba alamat kedua sebagai
    // cadangan
    private static final String[] ALAMAT_API = {
            "https://api-hari-libur.pages.dev/api/today",
            "https://api-hari-libur.com/api/today"
    };

    // hasilnya nama hari libur kalau hari ini libur, atau null kalau hari kerja
    // atau gagal cek
    public static String cek() {
        for (String alamat : ALAMAT_API) {
            try {
                String json = ambilIsi(alamat);
                // spasi dibuang dulu supaya pengecekan tetap cocok walaupun format JSON-nya
                // memakai spasi
                String rapat = json.replace(" ", "");
                if (rapat.contains("\"is_holiday\":true")) {
                    return ambilNamaLibur(json);
                }
                System.out.println("[URL] " + alamat + " -> hari ini bukan hari libur");
                return null;
            } catch (IOException e) {
                // alamat ini gagal, lanjut ke alamat cadangan
                System.out.println("[URL] Gagal mengakses " + alamat + " (" + e.getMessage() + ")");
            }
        }
        System.out.println("[URL] Tidak bisa cek hari libur, layanan dianggap buka.");
        return null;
    }

    // mengambil seluruh isi alamat URL sebagai satu teks
    private static String ambilIsi(String alamat) throws IOException {
        URL url = URI.create(alamat).toURL();
        HttpURLConnection koneksi = (HttpURLConnection) url.openConnection();
        // batas waktu 3 detik supaya server tidak lama tertahan saat menyala
        koneksi.setConnectTimeout(3000);
        koneksi.setReadTimeout(3000);
        // sebagian server menolak permintaan tanpa User-Agent, jadi diberi nama
        // aplikasi
        koneksi.setRequestProperty("User-Agent", "LabSync/1.0");

        int kode = koneksi.getResponseCode();
        if (kode != 200) {
            throw new IOException("HTTP " + kode);
        }
        StringBuilder isi = new StringBuilder();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(koneksi.getInputStream(), StandardCharsets.UTF_8))) {
            String baris;
            while ((baris = in.readLine()) != null) {
                isi.append(baris);
            }
        } finally {
            koneksi.disconnect();
        }
        return isi.toString();
    }

    // mengambil nama libur pertama di "holiday_list":["..."] dengan cara mencari
    // tanda kutip,
    // sengaja dibuat sederhana supaya tidak perlu library JSON tambahan
    private static String ambilNamaLibur(String json) {
        int awalDaftar = json.indexOf("\"holiday_list\"");
        if (awalDaftar >= 0) {
            // cari kurung siku pembuka daftar, lalu tanda kutip pembuka dan penutup nama
            // pertama
            int kutipBuka = json.indexOf('"', json.indexOf('[', awalDaftar) + 1);
            int kutipTutup = json.indexOf('"', kutipBuka + 1);
            if (kutipBuka > 0 && kutipTutup > kutipBuka) {
                return json.substring(kutipBuka + 1, kutipTutup);
            }
        }
        // kalau namanya tidak ditemukan, dipakai teks umum
        return "Hari libur nasional";
    }
}