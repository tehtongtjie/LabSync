package peminjaman;

/** Satu jenis alat lab, misalnya "Proyektor Epson" sebanyak 3 unit. */
public class Alat {

    private final String kode;
    private final String nama;
    private final int total;
    private final int maksJam;   // lama pinjam maksimal
    private int tersedia;

    public Alat(String kode, String nama, int total, int maksJam) {
        this.kode = kode;
        this.nama = nama;
        this.total = total;
        this.maksJam = maksJam;
        this.tersedia = total;
    }

    public String getKode() { return kode; }
    public String getNama() { return nama; }
    public int getTotal() { return total; }
    public int getMaksJam() { return maksJam; }
    public int getTersedia() { return tersedia; }

    public void kurangi() { tersedia--; }
    public void tambah() { tersedia++; }
}
