package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Pilihan bersegmen (seperti tab kecil), dipakai untuk memilih lab. */
public class Segmen extends JPanel {

    private final List<Bagian> bagian = new ArrayList<>();
    private int terpilih = 0;
    private final IntConsumer saatBerubah;

    public Segmen(String[] pilihan, IntConsumer saatBerubah) {
        super(new FlowLayout(FlowLayout.LEFT, 4, 4));
        this.saatBerubah = saatBerubah;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        for (int i = 0; i < pilihan.length; i++) {
            Bagian b = new Bagian(i, pilihan[i]);
            bagian.add(b);
            add(b);
        }
    }

    public int terpilih() {
        return terpilih;
    }

    public void pilih(int i) {
        terpilih = i;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        g2.setColor(Tema.HOVER);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
        g2.dispose();
        super.paintComponent(g);
    }

    private class Bagian extends JComponent {
        final int indeks;
        final String teks;

        Bagian(int indeks, String teks) {
            this.indeks = indeks;
            this.teks = teks;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            FontMetrics fm = getFontMetrics(Tema.huruf(Font.BOLD, 13));
            setPreferredSize(new Dimension(fm.stringWidth(teks) + 30, 34));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    pilih(indeks);
                    saatBerubah.accept(indeks);
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            boolean aktif = indeks == terpilih;
            if (aktif) {
                g2.setColor(new Color(15, 23, 42, 14));
                g2.fillRoundRect(0, 1, getWidth(), getHeight() - 1, 10, 10);
                g2.setColor(Tema.PERMUKAAN);
                g2.fillRoundRect(0, 0, getWidth(), getHeight() - 2, 10, 10);
            }
            g2.setFont(Tema.huruf(aktif ? Font.BOLD : Font.PLAIN, 13));
            g2.setColor(aktif ? Tema.TEKS : Tema.TEKS_2);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(teks, (getWidth() - fm.stringWidth(teks)) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}
