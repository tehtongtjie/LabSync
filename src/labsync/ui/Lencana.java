package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;

// label status berbentuk pil dengan titik warna di depannya, misalnya untuk status Dipinjam atau Menunggu
public class Lencana extends JLabel {

    private Color warna;
    // menentukan apakah titik warna di depan teks ikut digambar
    private final boolean titik;

    // warna diambil otomatis dari teks statusnya, misalnya Dipinjam berwarna biru
    public Lencana(String teks) {
        this(teks, Tema.warnaStatus(teks), true);
    }

    public Lencana(String teks, Color warna, boolean titik) {
        super(teks, SwingConstants.CENTER);
        this.titik = titik;
        setFont(Tema.huruf(Font.BOLD, 12));
        // jarak kiri dibuat lebih lebar kalau ada titik, supaya titiknya tidak menabrak
        // teks
        setBorder(BorderFactory.createEmptyBorder(3, titik ? 20 : 10, 3, 10));
        atur(teks, warna);
    }

    // mengganti teks status, warnanya ikut menyesuaikan
    public void atur(String teks) {
        atur(teks, Tema.warnaStatus(teks));
    }

    // mengganti teks dan warna sekaligus
    public void atur(String teks, Color warna) {
        this.warna = warna;
        setText(teks);
        // teks memakai versi lebih gelap dari warnanya supaya mudah dibaca di atas
        // latar muda
        setForeground(warna.darker());
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int h = getHeight();
        // latar berbentuk pil, lengkungan sudutnya setinggi label supaya kedua ujungnya
        // bulat penuh
        g2.setColor(Tema.muda(warna, 0.12));
        g2.fillRoundRect(0, 0, getWidth(), h, h, h);
        // titik bulat 6 px di sisi kiri, posisinya di tengah secara tegak
        if (titik) {
            g2.setColor(warna);
            g2.fillOval(9, h / 2 - 3, 6, 6);
        }
        g2.dispose();
        // teks digambar setelah latar dan titik selesai
        super.paintComponent(g);
    }
}