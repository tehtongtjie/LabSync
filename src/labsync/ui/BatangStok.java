package labsync.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Batang stok tipis: hijau kalau banyak, oranye kalau menipis, merah kalau habis. */
public class BatangStok extends JComponent {

    private int ada;
    private int total = 1;

    public BatangStok() {
        setPreferredSize(new Dimension(100, 6));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
    }

    public void atur(int ada, int total) {
        this.ada = ada;
        this.total = Math.max(total, 1);
        repaint();
    }

    public static Color warnaUntuk(int ada, int total) {
        if (ada <= 0) return Tema.BAHAYA;
        if (ada * 3 <= total) return Tema.PERINGATAN;
        return Tema.SUKSES;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int h = getHeight();
        g2.setColor(Tema.HOVER);
        g2.fillRoundRect(0, 0, getWidth(), h, h, h);
        int isi = (int) Math.round(getWidth() * Math.max(0, Math.min(ada, total)) / (double) total);
        if (isi > 0) {
            g2.setColor(warnaUntuk(ada, total));
            g2.fillRoundRect(0, 0, Math.max(isi, h), h, h, h);
        }
        g2.dispose();
    }
}
