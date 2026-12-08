package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;

/** Panel putih bersudut bulat dengan garis tepi tipis. Bisa berkedip sebentar (dipakai saat stok berubah). */
public class Kartu extends JPanel {

    private Color sorot = null;

    public Kartu(LayoutManager layout) {
        this(layout, 20);
    }

    public Kartu(LayoutManager layout, int padding) {
        super(layout);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    /** Mewarnai kartu secara tetap (null = kembali putih). */
    public void tandai(Color warna) {
        sorot = warna;
        repaint();
    }

    public void kedip(Color warna) {
        sorot = warna;
        repaint();
        Timer t = new Timer(900, e -> {
            sorot = null;
            repaint();
        });
        t.setRepeats(false);
        t.start();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int w = getWidth() - 1, h = getHeight() - 3;
        g2.setColor(new Color(15, 23, 42, 8));
        g2.fillRoundRect(0, 2, w, h, 14, 14);
        g2.setColor(sorot != null ? Tema.muda(sorot, 0.08) : Tema.PERMUKAAN);
        g2.fillRoundRect(0, 0, w, h, 14, 14);
        g2.setColor(sorot != null ? sorot : Tema.GARIS);
        g2.setStroke(new BasicStroke(sorot != null ? 2f : 1f));
        g2.drawRoundRect(0, 0, w, h, 14, 14);
        g2.dispose();
        super.paintComponent(g);
    }
}
