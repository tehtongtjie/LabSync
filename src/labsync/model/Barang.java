package labsync.model;

/**
 * Satu jenis barang di satu lab, misalnya "Headphone" di Lab 2 sebanyak 10
 * unit.
 *
 * Kategori:
 * PINJAM -> boleh dipinjam (LCD proyektor, headphone, kabel HDMI)
 * TETAP -> tidak boleh dibawa keluar (komputer, keyboard, mouse), hanya bisa
 * dilaporkan rusak
 */
public class Barang {

    private final String lab;
    private final String kode;
    private final String nama;
    private final int jumlah;
    private final String kategori;
    private final int maksJam;

    private int dipinjam = 0; // unit yang sedang di tangan peminjam
    private int tidakBisaPakai = 0; // unit rusak atau hilang (ada laporan yang belum selesai)

    public Barang(String lab, String kode, String nama, int jumlah, String kategori, int maksJam) {
        this.lab = lab;
        this.kode = kode;
        this.nama = nama;
        this.jumlah = jumlah;
        this.kategori = kategori;
        this.maksJam = maksJam;
    }

    /** Id unik barang di seluruh prodi, misalnya "L2-PRJ". */
    public String getId() {
        return lab + "-" + kode;
    }

    public String getLab() {
        return lab;
    }

    public String getKode() {
        return kode;
    }

    public String getNama() {
        return nama;
    }

    public int getJumlah() {
        return jumlah;
    }

    public String getKategori() {
        return kategori;
    }

    public int getMaksJam() {
        return maksJam;
    }

    public boolean bisaDipinjam() {
        return "PINJAM".equals(kategori);
    }

    public int getTidakBisaPakai() {
        return tidakBisaPakai;
    }

    public int tersedia() {
        return jumlah - dipinjam - tidakBisaPakai;
    }

    public void tambahDipinjam() {
        dipinjam++;
    }

    public void kurangiDipinjam() {
        dipinjam--;
    }

    public void tambahRusak() {
        tidakBisaPakai++;
    }

    public void kurangiRusak() {
        if (tidakBisaPakai > 0)
            tidakBisaPakai--;
    }

    public String keTeks() {
        return String.join(",", getId(), lab, kode, nama, String.valueOf(jumlah), String.valueOf(tersedia()),
                kategori, String.valueOf(maksJam), String.valueOf(tidakBisaPakai));
    }
}