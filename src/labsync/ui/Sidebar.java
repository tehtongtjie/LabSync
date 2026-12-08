package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Menu navigasi di sisi kiri: logo, daftar menu dengan ikon dan angka, dan area bawah. */
public class Sidebar extends JPanel {

    private final JPanel daftar = new JPanel();
    private final JPanel kaki = new JPanel(new BorderLayout());
    private final Map<String, Item> item = new LinkedHashMap<>();
    private final Consumer<String> saatDipilih;

    public Sidebar(String subjudul, Consumer<String> saatDipilih) {
        super(new BorderLayout());
        this.saatDipilih = saatDipilih;
        setBackground(Tema.PERMUKAAN);
        setPreferredSize(new Dimension(250, 0));
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Tema.GARIS));

        JPanel logo = new JPanel(new BorderLayout(10, 0));
        logo.setOpaque(false);
        logo.setBorder(BorderFactory.createEmptyBorder(22, 20, 22, 20));
        logo.add(new Logo(36), BorderLayout.WEST);
        JPanel teks = new JPanel(new BorderLayout());
        teks.setOpaque(false);
        teks.add(Tema.label("LabSync", Font.BOLD, 17, Tema.TEKS), BorderLayout.NORTH);
        teks.add(Tema.label(subjudul, Font.PLAIN, 12, Tema.PUDAR), BorderLayout.SOUTH);
        logo.add(teks, BorderLayout.CENTER);

        daftar.setOpaque(false);
        daftar.setLayout(new BoxLayout(daftar, BoxLayout.Y_AXIS));
        daftar.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));

        kaki.setOpaque(false);
        kaki.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.GARIS),
                BorderFactory.createEmptyBorder(14, 18, 16, 18)));

        add(logo, BorderLayout.NORTH);
        add(daftar, BorderLayout.CENTER);
        add(kaki, BorderLayout.SOUTH);
    }

    public void judulBagian(String teks) {
        JLabel l = Tema.label(teks.toUpperCase(), Font.BOLD, 11, Tema.PUDAR);
        l.setBorder(BorderFactory.createEmptyBorder(14, 10, 6, 10));
        l.setAlignmentX(LEFT_ALIGNMENT);
        daftar.add(l);
    }

    public void tambah(String id, String teks, Ikon.Jenis ikon) {
        Item i = new Item(id, teks, ikon);
        item.put(id, i);
        daftar.add(i);
        daftar.add(Box.createVerticalStrut(2));
        if (item.size() == 1) i.terpilih = true;
    }

    public void pilih(String id) {
        for (Item i : item.values()) {
            i.terpilih = i.id.equals(id);
            i.repaint();
        }
    }

    public void angka(String id, int n) {
        Item i = item.get(id);
        if (i != null && i.angka != n) {
            i.angka = n;
            i.repaint();
        }
    }

    public JPanel kaki() {
        return kaki;
    }

    /** Satu baris menu. */
    private class Item extends JComponent {
        final String id;
        final String teks;
        final Ikon.Jenis ikon;
        boolean terpilih = false;
        boolean diatas = false;
        int angka = 0;

        Item(String id, String teks, Ikon.Jenis ikon) {
            this.id = id;
            this.teks = teks;
            this.ikon = ikon;
            setAlignmentX(LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(220, 40));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    pilih(Item.this.id);
                    saatDipilih.accept(Item.this.id);
                }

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

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            int w = getWidth(), h = getHeight();
            if (terpilih) {
                g2.setColor(Tema.muda(Tema.UTAMA, 0.09));
                g2.fillRoundRect(0, 0, w, h, 10, 10);
            } else if (diatas) {
                g2.setColor(Tema.HOVER);
                g2.fillRoundRect(0, 0, w, h, 10, 10);
            }
            Color warna = terpilih ? Tema.UTAMA : Tema.TEKS_2;
            new Ikon(ikon, 18, warna).paintIcon(this, g2, 12, (h - 18) / 2);
            g2.setFont(Tema.huruf(terpilih ? Font.BOLD : Font.PLAIN, 14));
            g2.setColor(terpilih ? Tema.UTAMA : Tema.TEKS);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(teks, 40, (h - fm.getHeight()) / 2 + fm.getAscent());

            if (angka > 0) {
                String a = String.valueOf(angka);
                g2.setFont(Tema.huruf(Font.BOLD, 11));
                fm = g2.getFontMetrics();
                int bw = Math.max(22, fm.stringWidth(a) + 12), bh = 20;
                g2.setColor(terpilih ? Tema.UTAMA : Tema.muda(Tema.BAHAYA, 0.14));
                g2.fillRoundRect(w - bw - 10, (h - bh) / 2, bw, bh, bh, bh);
                g2.setColor(terpilih ? Color.WHITE : Tema.BAHAYA);
                g2.drawString(a, w - bw - 10 + (bw - fm.stringWidth(a)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
            }
            g2.dispose();
        }
    }
}
