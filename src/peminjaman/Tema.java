package peminjaman;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;

/**
 * Tema tampilan modern buatan sendiri (Swing murni, tanpa library tambahan).
 * Berisi warna, huruf, dan komponen siap pakai: kartu, tombol bulat, batang stok, label status.
 */
public final class Tema {

    // ===== Warna =====
    public static final Color UTAMA = new Color(79, 70, 229);        // ungu-biru
    public static final Color UTAMA_GELAP = new Color(55, 48, 163);
    public static final Color LATAR = new Color(243, 245, 250);
    public static final Color KARTU = Color.WHITE;
    public static final Color GARIS = new Color(226, 230, 238);
    public static final Color TEKS = new Color(31, 41, 55);
    public static final Color TEKS_PUDAR = new Color(107, 114, 128);
    public static final Color HIJAU = new Color(22, 163, 74);
    public static final Color MERAH = new Color(220, 38, 38);
    public static final Color KUNING = new Color(217, 119, 6);
    public static final Color BIRU = new Color(37, 99, 235);

    // ===== Huruf =====
    public static final String HURUF = pilihHuruf();

    private Tema() {
    }

    private static String pilihHuruf() {
        String[] ada = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String calon : new String[]{"Segoe UI", "Inter", "Roboto", "Helvetica Neue", "Arial"}) {
            if (Arrays.asList(ada).contains(calon)) return calon;
        }
        return Font.SANS_SERIF;
    }

    public static Font huruf(int gaya, int ukuran) {
        return new Font(HURUF, gaya, ukuran);
    }

    /** Dipanggil sekali di awal main(), mengatur huruf dan warna bawaan Swing. */
    public static void pasang() {
        Font biasa = huruf(Font.PLAIN, 14);
        for (String kunci : new String[]{"Label.font", "Button.font", "Table.font", "TableHeader.font",
                "TextField.font", "OptionPane.messageFont", "OptionPane.buttonFont", "List.font"}) {
            UIManager.put(kunci, biasa);
        }
        UIManager.put("Panel.background", LATAR);
        UIManager.put("OptionPane.background", Color.WHITE);
        UIManager.put("Table.selectionBackground", new Color(224, 231, 255));
        UIManager.put("Table.selectionForeground", TEKS);
    }

    public static JLabel label(String teks, int gaya, int ukuran, Color warna) {
        JLabel l = new JLabel(teks);
        l.setFont(huruf(gaya, ukuran));
        l.setForeground(warna);
        return l;
    }

    /** Scroll pane tanpa bingkai dengan scrollbar tipis. */
    public static JScrollPane gulir(JComponent isi) {
        JScrollPane sp = new JScrollPane(isi);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setOpaque(false);
        sp.setOpaque(false);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
        sp.getVerticalScrollBar().setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                thumbColor = new Color(203, 208, 218);
                trackColor = LATAR;
            }

            @Override
            protected JButton createDecreaseButton(int o) {
                return tombolKosong();
            }

            @Override
            protected JButton createIncreaseButton(int o) {
                return tombolKosong();
            }

            private JButton tombolKosong() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                return b;
            }
        });
        return sp;
    }

    static void halus(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    // =====================================================================
    /** Panel putih bersudut bulat dengan bayangan tipis. Bisa diberi sorotan (kedip). */
    public static class Kartu extends JPanel {
        private Color sorot = null;

        public Kartu(LayoutManager layout) {
            super(layout);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        }

        /** Kartu berkedip sebentar dengan warna tertentu (dipakai saat stok berubah). */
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
            halus(g2);
            int w = getWidth(), h = getHeight();
            g2.setColor(new Color(0, 0, 0, 14));
            g2.fillRoundRect(1, 3, w - 2, h - 3, 18, 18);
            g2.setColor(KARTU);
            g2.fillRoundRect(0, 0, w - 2, h - 4, 18, 18);
            g2.setColor(sorot != null ? sorot : GARIS);
            g2.setStroke(new BasicStroke(sorot != null ? 2.5f : 1f));
            g2.drawRoundRect(0, 0, w - 3, h - 5, 18, 18);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // =====================================================================
    /** Tombol bersudut bulat dengan efek hover. */
    public static class Tombol extends JButton {
        private final Color warna;
        private final boolean garisSaja;
        private boolean diatas = false;

        public Tombol(String teks, Color warna) {
            this(teks, warna, false);
        }

        public Tombol(String teks, Color warna, boolean garisSaja) {
            super(teks);
            this.warna = warna;
            this.garisSaja = garisSaja;
            setFont(huruf(Font.BOLD, 14));
            setForeground(garisSaja ? warna : Color.WHITE);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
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

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            halus(g2);
            Color dasar = isEnabled() ? warna : new Color(203, 208, 218);
            if (isEnabled() && (diatas || getModel().isPressed())) dasar = dasar.darker();
            if (garisSaja) {
                g2.setColor(diatas && isEnabled() ? new Color(dasar.getRed(), dasar.getGreen(), dasar.getBlue(), 25) : Color.WHITE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(dasar);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                setForeground(dasar);
            } else {
                g2.setColor(dasar);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                setForeground(Color.WHITE);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // =====================================================================
    /** Batang stok bersudut bulat. Hijau kalau banyak, kuning kalau menipis, merah kalau habis. */
    public static class BatangStok extends JComponent {
        private int ada;
        private int total = 1;

        public BatangStok() {
            setPreferredSize(new Dimension(100, 8));
        }

        public void atur(int ada, int total) {
            this.ada = ada;
            this.total = Math.max(total, 1);
            repaint();
        }

        public static Color warnaUntuk(int ada, int total) {
            if (ada <= 0) return MERAH;
            if (ada * 3 <= total) return KUNING;
            return HIJAU;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            halus(g2);
            int h = getHeight();
            g2.setColor(new Color(229, 231, 235));
            g2.fillRoundRect(0, 0, getWidth(), h, h, h);
            int isi = (int) Math.round(getWidth() * Math.max(0, Math.min(ada, total)) / (double) total);
            if (isi > 0) {
                g2.setColor(warnaUntuk(ada, total));
                g2.fillRoundRect(0, 0, Math.max(isi, h), h, h, h);
            }
            g2.dispose();
        }
    }

    // =====================================================================
    /** Label status kecil dengan latar bulat, misalnya "TERLAMBAT" atau "Tersedia". */
    public static class Pil extends JLabel {
        private Color warna;

        public Pil(String teks, Color warna) {
            super(teks, SwingConstants.CENTER);
            setFont(huruf(Font.BOLD, 12));
            setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
            atur(teks, warna);
        }

        public void atur(String teks, Color warna) {
            setText(teks);
            this.warna = warna;
            setForeground(warna);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            halus(g2);
            g2.setColor(new Color(warna.getRed(), warna.getGreen(), warna.getBlue(), 30));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // =====================================================================
    /** Bulatan berisi kode alat (pengganti ikon). */
    public static class Lencana extends JComponent {
        private final String teks;
        private final Color warna;

        public Lencana(String teks, Color warna, int ukuran) {
            this.teks = teks;
            this.warna = warna;
            setPreferredSize(new Dimension(ukuran, ukuran));
            setMinimumSize(new Dimension(ukuran, ukuran));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            halus(g2);
            int s = Math.min(getWidth(), getHeight());
            g2.setColor(new Color(warna.getRed(), warna.getGreen(), warna.getBlue(), 35));
            g2.fillRoundRect(0, 0, s, s, 14, 14);
            g2.setColor(warna);
            g2.setFont(huruf(Font.BOLD, teks.length() > 3 ? s / 4 : s / 3));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(teks, (s - fm.stringWidth(teks)) / 2, (s - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Warna lencana yang konsisten untuk setiap kode alat. */
    public static Color warnaKode(String kode) {
        Color[] pilihan = {UTAMA, BIRU, new Color(13, 148, 136), new Color(192, 38, 211),
                new Color(234, 88, 12), new Color(2, 132, 199), new Color(101, 163, 13)};
        return pilihan[Math.abs(kode.hashCode()) % pilihan.length];
    }

    // =====================================================================
    /** Kepala jendela dengan gradasi warna. */
    public static class Kepala extends JPanel {
        public Kepala(String judul, String subjudul) {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
            JPanel teks = new JPanel(new BorderLayout(0, 2));
            teks.setOpaque(false);
            teks.add(label(judul, Font.BOLD, 22, Color.WHITE), BorderLayout.NORTH);
            teks.add(label(subjudul, Font.PLAIN, 13, new Color(224, 231, 255)), BorderLayout.SOUTH);
            add(teks, BorderLayout.WEST);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setPaint(new GradientPaint(0, 0, UTAMA, getWidth(), getHeight(), new Color(124, 58, 237)));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // =====================================================================
    /** Baris notifikasi di bagian bawah jendela, berwarna sesuai jenis pesan. */
    public static class Notifikasi extends JLabel {
        private Color warna = TEKS_PUDAR;
        private final Timer pudar;

        public Notifikasi() {
            super(" ", SwingConstants.CENTER);
            setFont(huruf(Font.BOLD, 14));
            setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
            pudar = new Timer(6000, e -> tampil(" ", TEKS_PUDAR));
            pudar.setRepeats(false);
        }

        public void tampil(String teks, Color warna) {
            this.warna = warna;
            setText(teks);
            setForeground(warna.equals(TEKS_PUDAR) ? TEKS_PUDAR : warna.darker());
            repaint();
            if (!teks.isBlank()) pudar.restart();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (!getText().isBlank() && !warna.equals(TEKS_PUDAR)) {
                Graphics2D g2 = (Graphics2D) g.create();
                halus(g2);
                g2.setColor(new Color(warna.getRed(), warna.getGreen(), warna.getBlue(), 28));
                g2.fillRoundRect(4, 2, getWidth() - 8, getHeight() - 4, 14, 14);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
