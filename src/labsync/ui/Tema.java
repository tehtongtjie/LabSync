package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.util.Arrays;

// kumpulan warna, huruf, dan pengaturan dasar tampilan yang dipakai semua jendela LabSync
// semua komponen di package ui mengambil warna dari sini supaya tampilannya seragam
// latarnya abu terang, kartunya putih bergaris tipis, dan warna utamanya indigo
public final class Tema {

    // warna netral untuk latar, garis, dan teks
    public static final Color LATAR = new Color(248, 250, 252);
    public static final Color PERMUKAAN = Color.WHITE;
    public static final Color GARIS = new Color(226, 232, 240);
    public static final Color GARIS_TEBAL = new Color(203, 213, 225);
    public static final Color TEKS = new Color(15, 23, 42);
    // teks kedua untuk keterangan yang tidak terlalu penting
    public static final Color TEKS_2 = new Color(71, 85, 105);
    // teks paling pudar, misalnya untuk petunjuk di kolom isian
    public static final Color PUDAR = new Color(148, 163, 184);
    public static final Color HOVER = new Color(241, 245, 249);

    // warna aksen: UTAMA untuk tombol dan pilihan aktif, sisanya untuk menandai
    // status
    public static final Color UTAMA = new Color(79, 70, 229);
    public static final Color SUKSES = new Color(5, 150, 105);
    public static final Color PERINGATAN = new Color(217, 119, 6);
    public static final Color BAHAYA = new Color(225, 29, 72);
    public static final Color INFO = new Color(37, 99, 235);

    // nama huruf yang dipakai, ditentukan sekali saat kelas ini pertama kali dimuat
    public static final String HURUF = pilihHuruf();

    // kelas ini hanya berisi nilai dan method static, jadi konstruktornya dibuat
    // private agar tidak bisa dibuat objeknya
    private Tema() {
    }

    // memilih huruf pertama yang terpasang di komputer sesuai urutan daftar
    // kalau tidak ada satu pun, dipakai huruf sans serif bawaan Java
    private static String pilihHuruf() {
        String[] ada = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String calon : new String[] { "Segoe UI", "Inter", "Roboto", "Helvetica Neue", "Arial" }) {
            if (Arrays.asList(ada).contains(calon))
                return calon;
        }
        return Font.SANS_SERIF;
    }

    // membuat objek Font dengan huruf yang sudah dipilih, gaya dan ukurannya bisa
    // diatur
    public static Font huruf(int gaya, int ukuran) {
        return new Font(HURUF, gaya, ukuran);
    }

    // membuat JLabel sekaligus mengatur huruf dan warnanya dalam satu baris
    public static JLabel label(String teks, int gaya, int ukuran, Color warna) {
        JLabel l = new JLabel(teks);
        l.setFont(huruf(gaya, ukuran));
        l.setForeground(warna);
        return l;
    }

    // membuat versi pucat dari sebuah warna dengan mencampurnya dengan putih
    // kadar bernilai 0 sampai 1, makin kecil kadarnya makin mendekati putih
    public static Color muda(Color c, double kadar) {
        return new Color((int) (255 - (255 - c.getRed()) * kadar),
                (int) (255 - (255 - c.getGreen()) * kadar),
                (int) (255 - (255 - c.getBlue()) * kadar));
    }

    // menentukan warna berdasarkan teks status, dipakai Lencana dan Tabel di semua
    // halaman
    // pengecekan berurutan dari atas, jadi status bermasalah (merah) diperiksa
    // paling dulu
    public static Color warnaStatus(String status) {
        String s = status.toLowerCase();
        // merah untuk status bermasalah
        if (s.contains("terlambat") || s.contains("tidak kembali") || s.contains("hilang") || s.contains("rusak")
                || s.equals("baru") || s.contains("ditolak") || s.contains("habis") || s.contains("tutup"))
            return BAHAYA;
        // oranye untuk status yang masih menunggu tindakan
        if (s.contains("menunggu") || s.contains("dikembalikan") || s.contains("tinggal"))
            return PERINGATAN;
        // hijau untuk status aman
        if (s.contains("selesai") || s.contains("tersedia") || s.contains("buka") || s.contains("aktif"))
            return SUKSES;
        // biru untuk barang yang sedang dipinjam
        if (s.contains("dipinjam"))
            return INFO;
        return TEKS_2;
    }

    // menyalakan antialiasing supaya garis, lengkungan, dan teks tidak terlihat
    // bergerigi
    public static void halus(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    // dipanggil sekali di awal main() untuk mengganti huruf dan warna bawaan
    // komponen Swing
    // tujuannya supaya komponen biasa yang tidak digambar sendiri tetap mengikuti
    // tema
    public static void pasang() {
        Font biasa = huruf(Font.PLAIN, 14);
        for (String k : new String[] { "Label.font", "Button.font", "Table.font", "TableHeader.font", "TextField.font",
                "ComboBox.font", "OptionPane.messageFont", "OptionPane.buttonFont", "List.font", "RadioButton.font",
                "Spinner.font", "TabbedPane.font" }) {
            UIManager.put(k, biasa);
        }
        UIManager.put("Panel.background", LATAR);
        UIManager.put("OptionPane.background", PERMUKAAN);
        UIManager.put("RadioButton.background", PERMUKAAN);
        UIManager.put("ComboBox.background", PERMUKAAN);
        UIManager.put("ComboBox.selectionBackground", muda(UTAMA, 0.15));
        UIManager.put("ComboBox.selectionForeground", TEKS);
        UIManager.put("Table.selectionBackground", muda(UTAMA, 0.10));
        UIManager.put("Table.selectionForeground", TEKS);
        UIManager.put("List.selectionBackground", HOVER);
    }

    // membungkus komponen ke dalam JScrollPane tanpa bingkai dengan scrollbar tipis
    public static JScrollPane gulir(JComponent isi) {
        JScrollPane sp = new JScrollPane(isi);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        // hanya bisa digulir ke bawah, tidak ke samping
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        // jarak gulir per putaran roda mouse, nilai bawaannya terlalu kecil sehingga
        // terasa lambat
        sp.getVerticalScrollBar().setUnitIncrement(16);
        // lebar scrollbar dibuat 8 px
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
        sp.getVerticalScrollBar().setOpaque(false);
        sp.getVerticalScrollBar().setUI(new BasicScrollBarUI() {
            // batang geser berwarna abu, jalurnya dibuat transparan
            @Override
            protected void configureScrollBarColors() {
                thumbColor = GARIS_TEBAL;
                trackColor = new Color(0, 0, 0, 0);
            }

            // tombol panah atas dan bawah pada scrollbar dihilangkan
            @Override
            protected JButton createDecreaseButton(int o) {
                return kosong();
            }

            @Override
            protected JButton createIncreaseButton(int o) {
                return kosong();
            }

            // tombol berukuran 0 px sebagai pengganti tombol panah, jadi tidak terlihat
            // sama sekali
            private JButton kosong() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                return b;
            }
        });
        return sp;
    }
}