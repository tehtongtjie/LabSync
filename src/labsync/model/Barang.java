package labsync.model;

// data satu jenis barang di satu lab, misalnya Headphone di Lab 2 sebanyak 10 unit
// kategori barang:
//   PINJAM   boleh dipinjam (LCD proyektor, headphone, kabel HDMI)
//   TETAP    tidak boleh dibawa keluar (komputer, keyboard, mouse), hanya bisa dilaporkan rusak
// kelas ini sengaja tidak memakai synchronized sendiri, karena semua perubahan angkanya
// dilakukan dari dalam method ManajerLab yang sudah synchronized
public class Barang {

    private final String lab;
    private final String kode;
    private final String nama;
    // jumlah total unit yang dimiliki lab
    private final int jumlah;
    private final String kategori;
    // lama pinjam maksimal dalam jam, 0 untuk barang tetap
    private final int maksJam;

    private int dipinjam = 0; // unit yang sedang di tangan peminjam
    private int tidakBisaPakai = 0; // unit rusak atau hilang yang laporannya belum selesai

    public Barang(String lab, String kode, String nama, int jumlah, String kategori, int maksJam) {
        this.lab = lab;
        this.kode = kode;
        this.nama = nama;
        this.jumlah = jumlah;
        this.kategori = kategori;
        this.maksJam = maksJam;
    }

    // id unik barang di seluruh prodi, gabungan kode lab dan kode barang, misalnya
    // L2-LCD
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

    // hanya barang dengan kategori PINJAM yang boleh dipinjam
    public boolean bisaDipinjam() {
        return "PINJAM".equals(kategori);
    }

    public int getTidakBisaPakai() {
        return tidakBisaPakai;
    }

    // stok yang masih bisa dipinjam, yaitu jumlah total dikurangi yang sedang
    // dipinjam dan yang rusak
    // nilai inilah yang dicek di langkah 1 pada ManajerLab.pinjamInti
    public int tersedia() {
        return jumlah - dipinjam - tidakBisaPakai;
    }

    // dipanggil saat barang dipinjam, ini langkah 2 pada ManajerLab.pinjamInti
    public void tambahDipinjam() {
        dipinjam++;
    }

    // dipanggil saat barang dikembalikan, ditolak, atau dibatalkan
    public void kurangiDipinjam() {
        dipinjam--;
    }

    // satu unit ditandai tidak bisa dipakai karena ada laporan rusak atau hilang
    public void tambahRusak() {
        tidakBisaPakai++;
    }

    // satu unit bisa dipakai lagi setelah laporannya selesai, dijaga supaya tidak
    // menjadi minus
    public void kurangiRusak() {
        if (tidakBisaPakai > 0)
            tidakBisaPakai--;
    }

    // mengubah data menjadi satu baris teks untuk dikirim ke aplikasi lewat TCP
    // urutannya: id, lab, kode, nama, jumlah, tersedia, kategori, maksJam, rusak
    public String keTeks() {
        return String.join(",", getId(), lab, kode, nama, String.valueOf(jumlah), String.valueOf(tersedia()),
                kategori, String.valueOf(maksJam), String.valueOf(tidakBisaPakai));
    }
}