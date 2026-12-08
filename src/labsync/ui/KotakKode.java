package labsync.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Kotak bulat berisi kode barang (pengganti foto barang), warnanya tetap untuk setiap kode. */
public class KotakKode extends JComponent {

    private static final Color[] PILIHAN = {Tema.UTAMA, Tema.INFO, new Color(13, 148, 136), new Color(192, 38, 211),
            new Color(234, 88, 12), new Color(2, 132, 199), new Color(101, 163, 13), new Color(219, 39, 119)};

    private final String teks;
    private final Color warna;
    private final int ukuran;

    public KotakKode(String teks, int ukuran) {
        this.teks = teks;
        this.ukuran = ukuran;
        this.warna = PILIHAN[Math.abs(teks.hashCode()) % PILIHAN.length];
        setPreferredSize(new Dimension(ukuran, ukuran));
        setMinimumSize(new Dimension(ukuran, ukuran));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int s = ukuran, y = (getHeight() - s) / 2;
        g2.setColor(Tema.muda(warna, 0.12));
        g2.fillRoundRect(0, y, s, s, 12, 12);
        g2.setColor(warna);
        g2.setFont(Tema.huruf(Font.BOLD, teks.length() > 3 ? s / 4 : s / 3));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(teks, (s - fm.stringWidth(teks)) / 2, y + (s - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }
}
