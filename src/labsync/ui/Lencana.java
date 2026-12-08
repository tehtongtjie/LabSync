package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Label status berbentuk pil dengan titik warna di depannya, misalnya "● Dipinjam". */
public class Lencana extends JLabel {

    private Color warna;
    private final boolean titik;

    public Lencana(String teks) {
        this(teks, Tema.warnaStatus(teks), true);
    }

    public Lencana(String teks, Color warna, boolean titik) {
        super(teks, SwingConstants.CENTER);
        this.titik = titik;
        setFont(Tema.huruf(Font.BOLD, 12));
        setBorder(BorderFactory.createEmptyBorder(3, titik ? 20 : 10, 3, 10));
        atur(teks, warna);
    }

    public void atur(String teks) {
        atur(teks, Tema.warnaStatus(teks));
    }

    public void atur(String teks, Color warna) {
        this.warna = warna;
        setText(teks);
        setForeground(warna.darker());
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int h = getHeight();
        g2.setColor(Tema.muda(warna, 0.12));
        g2.fillRoundRect(0, 0, getWidth(), h, h, h);
        if (titik) {
            g2.setColor(warna);
            g2.fillOval(9, h / 2 - 3, 6, 6);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
