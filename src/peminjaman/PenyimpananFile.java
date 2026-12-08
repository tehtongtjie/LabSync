package peminjaman;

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
import java.util.List;
import java.util.Map;

/**
 * MODUL 1 (Stream I/O): semua urusan baca dan tulis file ada di sini.
 *
 *  alat.csv                 -> daftar inventaris (dibaca saat server start, dibuat otomatis kalau belum ada)
 *  peminjaman_aktif.csv     -> pinjaman yang belum kembali (ditulis ulang setiap ada perubahan,
 *                              dibaca lagi saat server start, jadi data tidak hilang kalau server mati)
 *  riwayat_peminjaman.csv   -> catatan semua kejadian (mode append, tidak pernah ditimpa)
 */
public class PenyimpananFile {

    private static final String FILE_ALAT = "alat.csv";
    private static final String FILE_AKTIF = "peminjaman_aktif.csv";
    private static final String FILE_RIWAYAT = "riwayat_peminjaman.csv";

    private static final String[] ALAT_BAWAAN = {
            "# kode,nama,jumlah,maks_jam",
            "PRJ,Proyektor Epson,3,4",
            "HDMI,Kabel HDMI,5,4",
            "LPT,Laptop Lab,4,3",
            "SPK,Speaker Portable,2,4",
            "PTR,Pointer Presentasi,3,4",
            "EXT,Terminal Listrik,1,4"
    };

    public Map<String, Alat> bacaAlat() throws IOException {
        File f = new File(FILE_ALAT);
        if (!f.exists()) {
            tulisBaris(FILE_ALAT, List.of(ALAT_BAWAAN), false);
            System.out.println("[FILE] " + FILE_ALAT + " belum ada, dibuat dengan data contoh.");
        }
        Map<String, Alat> hasil = new LinkedHashMap<>();
        for (String baris : bacaBaris(FILE_ALAT)) {
            if (baris.isBlank() || baris.startsWith("#")) continue;
            String[] k = baris.split(",");
            hasil.put(k[0].trim(), new Alat(k[0].trim(), k[1].trim(),
                    Integer.parseInt(k[2].trim()), Integer.parseInt(k[3].trim())));
        }
        return hasil;
    }

    public List<Peminjaman> bacaPinjamanAktif() throws IOException {
        List<Peminjaman> hasil = new ArrayList<>();
        if (!new File(FILE_AKTIF).exists()) return hasil;
        for (String baris : bacaBaris(FILE_AKTIF)) {
            if (!baris.isBlank()) hasil.add(Peminjaman.dariCsv(baris));
        }
        return hasil;
    }

    /** Ditulis ulang total (bukan append), karena isinya selalu "keadaan sekarang". */
    public void simpanPinjamanAktif(Collection<Peminjaman> daftar) {
        List<String> baris = new ArrayList<>();
        for (Peminjaman p : daftar) baris.add(p.keCsv());
        try {
            tulisBaris(FILE_AKTIF, baris, false);
        } catch (IOException e) {
            System.err.println("[FILE] Gagal menyimpan " + FILE_AKTIF + ": " + e.getMessage());
        }
    }

    public void catatRiwayat(String aksi, Peminjaman p, String keterangan) {
        String baris = String.join(",", LocalDateTime.now().withNano(0).toString(), aksi,
                p.getId(), p.getNim(), p.getNama(), p.getKodeAlat(), keterangan);
        try {
            tulisBaris(FILE_RIWAYAT, List.of(baris), true);
        } catch (IOException e) {
            System.err.println("[FILE] Gagal menulis riwayat: " + e.getMessage());
        }
    }

    private static List<String> bacaBaris(String namaFile) throws IOException {
        List<String> hasil = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(namaFile), StandardCharsets.UTF_8))) {
            String baris;
            while ((baris = in.readLine()) != null) hasil.add(baris);
        }
        return hasil;
    }

    private static void tulisBaris(String namaFile, List<String> isi, boolean append) throws IOException {
        try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(namaFile, append), StandardCharsets.UTF_8))) {
            for (String baris : isi) {
                out.write(baris);
                out.newLine();
            }
        }
    }
}
