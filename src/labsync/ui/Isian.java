package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JTextField;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

/** Kolom isian bersudut bulat dengan teks petunjuk (placeholder) dan garis fokus indigo. */
public class Isian extends JTextField {

    private final String petunjuk;

    public Isian(String petunjuk) {
        this.petunjuk = petunjuk;
        setOpaque(false);
        setFont(Tema.huruf(Font.PLAIN, 15));
        setForeground(Tema.TEKS);
        setCaretColor(Tema.UTAMA);
        setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int w = getWidth(), h = getHeight();
        if (hasFocus()) {
            g2.setColor(Tema.muda(Tema.UTAMA, 0.18));
            g2.setStroke(new BasicStroke(4f));
            g2.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
        }
        g2.setColor(Tema.PERMUKAAN);
        g2.fillRoundRect(2, 2, w - 5, h - 5, 10, 10);
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(hasFocus() ? Tema.UTAMA : Tema.GARIS_TEBAL);
        g2.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
        g2.dispose();
        super.paintComponent(g);
        if (getText().isEmpty() && !hasFocus()) {
            Graphics2D g3 = (Graphics2D) g.create();
            Tema.halus(g3);
            g3.setColor(Tema.PUDAR);
            g3.setFont(getFont());
            g3.drawString(petunjuk, getInsets().left, (h - g3.getFontMetrics().getHeight()) / 2 + g3.getFontMetrics().getAscent());
            g3.dispose();
        }
    }

    @Override
    public void setText(String t) {
        super.setText(t);
        repaint();
    }

    public static Color warnaFokus() {
        return Tema.UTAMA;
    }
}
