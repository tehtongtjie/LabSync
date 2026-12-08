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

/**
 * Tombol bersudut bulat dengan beberapa gaya:
 *   PRIMER   -> latar indigo (aksi utama)
 *   SUKSES / BAHAYA / PERINGATAN -> latar berwarna
 *   SEKUNDER -> latar putih bergaris (aksi biasa)
 *   HANTU    -> tanpa latar (aksi ringan)
 */
public class Tombol extends JButton {

    public enum Gaya { PRIMER, SUKSES, BAHAYA, PERINGATAN, SEKUNDER, HANTU }

    private final Gaya gaya;
    private boolean diatas = false;

    public Tombol(String teks, Gaya gaya) {
        this(teks, gaya, null);
    }

    public Tombol(String teks, Gaya gaya, Ikon.Jenis ikon) {
        super(teks);
        this.gaya = gaya;
        setFont(Tema.huruf(Font.BOLD, 13));
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        setIconTextGap(8);
        if (ikon != null) setIcon(new Ikon(ikon, 15, warnaTeks()));
        setForeground(warnaTeks());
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

    public Tombol kecil() {
        setFont(Tema.huruf(Font.BOLD, 12));
        setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        return this;
    }

    private Color warnaDasar() {
        switch (gaya) {
            case PRIMER:     return Tema.UTAMA;
            case SUKSES:     return Tema.SUKSES;
            case BAHAYA:     return Tema.BAHAYA;
            case PERINGATAN: return Tema.PERINGATAN;
            default:         return Tema.TEKS;
        }
    }

    private Color warnaTeks() {
        return gaya == Gaya.SEKUNDER || gaya == Gaya.HANTU ? Tema.TEKS : Color.WHITE;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int w = getWidth(), h = getHeight();
        boolean aktif = isEnabled();
        if (gaya == Gaya.SEKUNDER) {
            g2.setColor(aktif && diatas ? Tema.HOVER : Tema.PERMUKAAN);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.setColor(Tema.GARIS_TEBAL);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
        } else if (gaya == Gaya.HANTU) {
            if (aktif && diatas) {
                g2.setColor(Tema.HOVER);
                g2.fillRoundRect(0, 0, w, h, 10, 10);
            }
        } else {
            Color c = aktif ? warnaDasar() : Tema.GARIS_TEBAL;
            if (aktif && (diatas || getModel().isPressed())) c = c.darker();
            g2.setColor(c);
            g2.fillRoundRect(0, 0, w, h, 10, 10);
        }
        g2.dispose();
        setForeground(aktif ? warnaTeks() : (gaya == Gaya.SEKUNDER || gaya == Gaya.HANTU ? Tema.PUDAR : Color.WHITE));
        super.paintComponent(g);
    }

    @Override
    public void setIcon(Icon ikon) {
        super.setIcon(ikon);
        setDisabledIcon(ikon);
    }
}
