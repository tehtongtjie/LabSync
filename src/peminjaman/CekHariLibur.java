package peminjaman;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * MODUL 2 (URL & URLConnection): mengecek ke internet apakah hari ini libur nasional.
 * Kalau libur, lab tutup dan peminjaman ditolak.
 *
 * API publik yang dipakai mengembalikan JSON seperti:
 *   {"date":"2026-12-25","is_holiday":true,"is_national_holiday":true,
 *    "holiday_list":["Hari Raya Natal"]}
 *
 * Kalau internet mati atau API tidak bisa diakses, layanan dianggap BUKA
 * supaya peminjaman tetap bisa dipakai.
 */
public class CekHariLibur {

    private static final String[] ALAMAT_API = {
            "https://api-hari-libur.pages.dev/api/today",
            "https://api-hari-libur.com/api/today"
    };

    /** @return nama hari libur kalau hari ini libur, atau null kalau hari kerja / gagal cek */
    public static String cek() {
        for (String alamat : ALAMAT_API) {
            try {
                String json = ambilIsi(alamat);
                String rapat = json.replace(" ", "");
                if (rapat.contains("\"is_holiday\":true")) {
                    return ambilNamaLibur(json);
                }
                System.out.println("[URL] " + alamat + " -> hari ini bukan hari libur");
                return null;
            } catch (IOException e) {
                System.out.println("[URL] Gagal mengakses " + alamat + " (" + e.getMessage() + ")");
            }
        }
        System.out.println("[URL] Tidak bisa cek hari libur, layanan dianggap buka.");
        return null;
    }

    private static String ambilIsi(String alamat) throws IOException {
        URL url = URI.create(alamat).toURL();
        HttpURLConnection koneksi = (HttpURLConnection) url.openConnection();
        koneksi.setConnectTimeout(3000);
        koneksi.setReadTimeout(3000);
        koneksi.setRequestProperty("User-Agent", "AplikasiPeminjamanAlat/1.0");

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

    /** Ambil nama pertama di "holiday_list":["..."]. Sederhana, tanpa library JSON. */
    private static String ambilNamaLibur(String json) {
        int awalDaftar = json.indexOf("\"holiday_list\"");
        if (awalDaftar >= 0) {
            int kutipBuka = json.indexOf('"', json.indexOf('[', awalDaftar) + 1);
            int kutipTutup = json.indexOf('"', kutipBuka + 1);
            if (kutipBuka > 0 && kutipTutup > kutipBuka) {
                return json.substring(kutipBuka + 1, kutipTutup);
            }
        }
        return "Hari libur nasional";
    }
}
