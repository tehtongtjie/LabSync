package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

// tombol bersudut bulat yang dipakai di semua jendela LabSync
// tersedia beberapa gaya sesuai kepentingan aksinya:
//   PRIMER                       latar warna utama, untuk aksi utama
//   SUKSES, BAHAYA, PERINGATAN   latar hijau, merah, atau oranye sesuai sifat aksinya
//   SEKUNDER                     latar putih bergaris, untuk aksi biasa seperti Batal
//   HANTU                        tanpa latar, untuk aksi ringan
public class Tombol extends JButton {

    public enum Gaya {
        PRIMER, SUKSES, BAHAYA, PERINGATAN, SEKUNDER, HANTU
    }

    private final Gaya gaya;
    // bernilai true selama kursor mouse berada di atas tombol
    private boolean diatas = false;

    // tombol tanpa ikon
    public Tombol(String teks, Gaya gaya) {
        this(teks, gaya, null);
    }

    public Tombol(String teks, Gaya gaya, Ikon.Jenis ikon) {
        super(teks);
        this.gaya = gaya;
        setFont(Tema.huruf(Font.BOLD, 13));
        // latar, garis fokus, dan bingkai bawaan dimatikan karena bentuk tombol
        // digambar sendiri
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        // jarak antara ikon dan teks tombol
        setIconTextGap(8);
        // warna ikon disamakan dengan warna teks tombol
        if (ikon != null)
            setIcon(new Ikon(ikon, 15, warnaTeks()));
        setForeground(warnaTeks());

        // mencatat apakah mouse sedang di atas tombol untuk efek hover
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                diatas = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                diatas = false;
                repaint();
            }
        });
    }

    // mengubah tombol menjadi ukuran kecil, misalnya tombol Kembalikan di kartu
    // pinjaman AplikasiLab
    // mengembalikan this supaya bisa langsung dipakai, contohnya new
    // Tombol("Kembalikan", Gaya.SUKSES).kecil()
    public Tombol kecil() {
        setFont(Tema.huruf(Font.BOLD, 12));
        setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        return this;
    }

    // warna latar tombol sesuai gayanya
    private Color warnaDasar() {
        switch (gaya) {
            case PRIMER:
                return Tema.UTAMA;
            case SUKSES:
                return Tema.SUKSES;
            case BAHAYA:
                return Tema.BAHAYA;
            case PERINGATAN:
                return Tema.PERINGATAN;
            default:
                return Tema.TEKS;
        }
    }

    // tombol SEKUNDER dan HANTU berlatar terang sehingga teksnya gelap, gaya lain
    // berlatar pekat sehingga teksnya putih
    private Color warnaTeks() {
        return gaya == Gaya.SEKUNDER || gaya == Gaya.HANTU ? Tema.TEKS : Color.WHITE;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int w = getWidth(), h = getHeight();
        // aktif berarti tombol sedang bisa diklik, tidak dalam keadaan
        // setEnabled(false)
        boolean aktif = isEnabled();

        if (gaya == Gaya.SEKUNDER) {
            // latar putih yang berubah abu saat di-hover, ditambah garis tepi
            g2.setColor(aktif && diatas ? Tema.HOVER : Tema.PERMUKAAN);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.setColor(Tema.GARIS_TEBAL);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
        } else if (gaya == Gaya.HANTU) {
            // tidak ada latar sama sekali, latar abu baru muncul saat di-hover
            if (aktif && diatas) {
                g2.setColor(Tema.HOVER);
                g2.fillRoundRect(0, 0, w, h, 10, 10);
            }
        } else {
            // tombol berwarna, berubah abu kalau sedang nonaktif
            Color c = aktif ? warnaDasar() : Tema.GARIS_TEBAL;
            // warnanya dibuat lebih gelap saat di-hover atau ditekan sebagai tanda tombol
            // merespons
            if (aktif && (diatas || getModel().isPressed()))
                c = c.darker();
            g2.setColor(c);
            g2.fillRoundRect(0, 0, w, h, 10, 10);
        }
        g2.dispose();

        // warna teks ikut menyesuaikan, tombol terang yang nonaktif memakai teks pudar
        setForeground(aktif ? warnaTeks() : (gaya == Gaya.SEKUNDER || gaya == Gaya.HANTU ? Tema.PUDAR : Color.WHITE));
        // teks dan ikon digambar setelah latarnya selesai
        super.paintComponent(g);
    }

    // ikon saat tombol nonaktif disamakan dengan ikon biasa
    // kalau tidak, Swing otomatis membuat versi abu-abu yang kurang cocok dengan
    // latar tombol
    @Override
    public void setIcon(Icon ikon) {
        super.setIcon(ikon);
        setDisabledIcon(ikon);
    }
}