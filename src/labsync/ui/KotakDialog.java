package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Supplier;

/**
 * Pengganti JOptionPane yang mengikuti tema LabSync: kartu putih bersudut
 * bulat, ikon berwarna di kiri judul,
 * tombol Tombol (Batal = SEKUNDER, aksi = PRIMER/BAHAYA), pesan galat muncul di
 * dalam dialog.
 * Enter = setuju, Esc = batal, bagian atas bisa diseret.
 */
public class KotakDialog extends JDialog {

    /** Nada dialog: menentukan warna ikon dan warna tombol aksi. */
    public enum Nada {
        INFO(Tema.UTAMA, Ikon.Jenis.PETIR, Tombol.Gaya.PRIMER),
        SUKSES(Tema.SUKSES, Ikon.Jenis.SETUJU, Tombol.Gaya.SUKSES),
        PERINGATAN(Tema.PERINGATAN, Ikon.Jenis.PERINGATAN, Tombol.Gaya.PERINGATAN),
        BAHAYA(Tema.BAHAYA, Ikon.Jenis.LARANG, Tombol.Gaya.BAHAYA);

        final Color warna;
        final Ikon.Jenis ikon;
        final Tombol.Gaya gayaTombol;

        Nada(Color warna, Ikon.Jenis ikon, Tombol.Gaya gayaTombol) {
            this.warna = warna;
            this.ikon = ikon;
            this.gayaTombol = gayaTombol;
        }
    }

    private static final int SUDUT = 16;
    private static final int LEBAR = 440;

    private boolean disetujui = false;
    private final JLabel galat = Tema.label(" ", Font.PLAIN, 13, Tema.BAHAYA);

    private KotakDialog(Window induk, String judul, String pesan, Nada nada, Ikon.Jenis ikonKhusus,
            JComponent isi, String teksYa, String teksBatal, Supplier<String> periksa) {
        super(induk, judul, ModalityType.APPLICATION_MODAL);
        setUndecorated(true);
        boolean tembus = bisaTembus();
        if (tembus)
            setBackground(new Color(0, 0, 0, 0));

        JPanel kartu = new JPanel(new BorderLayout(0, 18)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Tema.halus(g2);
                int w = getWidth() - 1, h = getHeight() - 1;
                g2.setColor(Tema.PERMUKAAN);
                g2.fillRoundRect(0, 0, w, h, SUDUT, SUDUT);
                g2.setColor(Tema.GARIS_TEBAL);
                g2.drawRoundRect(0, 0, w, h, SUDUT, SUDUT);
                g2.dispose();
            }
        };
        kartu.setOpaque(!tembus);
        kartu.setBackground(Tema.PERMUKAAN);
        kartu.setBorder(BorderFactory.createEmptyBorder(22, 24, 20, 24));

        // ----- kepala: ikon dalam lingkaran + judul + pesan -----
        JPanel kepala = new JPanel(new BorderLayout(14, 0));
        kepala.setOpaque(false);
        kepala.add(new Lingkaran(ikonKhusus != null ? ikonKhusus : nada.ikon, nada.warna), BorderLayout.WEST);
        JPanel teks = new JPanel();
        teks.setOpaque(false);
        teks.setLayout(new BoxLayout(teks, BoxLayout.Y_AXIS));
        JLabel lJudul = Tema.label(judul, Font.BOLD, 17, Tema.TEKS);
        lJudul.setAlignmentX(0f);
        teks.add(lJudul);
        if (pesan != null && !pesan.isEmpty()) {
            teks.add(Box.createVerticalStrut(5));
            JLabel lPesan = Tema.label(html(pesan, LEBAR - 120), Font.PLAIN, 14, Tema.TEKS_2);
            lPesan.setAlignmentX(0f);
            teks.add(lPesan);
        }
        kepala.add(teks, BorderLayout.CENTER);
        kartu.add(kepala, BorderLayout.NORTH);
        geser(kepala);

        // ----- isi (formulir) + baris galat -----
        JPanel tengah = new JPanel(new BorderLayout(0, 8));
        tengah.setOpaque(false);
        if (isi != null) {
            isi.setOpaque(false);
            tengah.add(isi, BorderLayout.CENTER);
        }
        galat.setIcon(null);
        galat.setVisible(false);
        tengah.add(galat, BorderLayout.SOUTH);
        if (isi != null || periksa != null)
            kartu.add(tengah, BorderLayout.CENTER);

        // ----- tombol -----
        JPanel bawah = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bawah.setOpaque(false);
        Tombol ya = new Tombol(teksYa, nada.gayaTombol);
        if (teksBatal != null) {
            Tombol batal = new Tombol(teksBatal, Tombol.Gaya.SEKUNDER);
            batal.addActionListener(e -> dispose());
            bawah.add(batal);
        }
        ya.addActionListener(e -> {
            String salah = periksa == null ? null : periksa.get();
            if (salah != null) {
                galat.setText(salah);
                galat.setIcon(new Ikon(Ikon.Jenis.PERINGATAN, 15, Tema.BAHAYA));
                galat.setIconTextGap(8);
                galat.setVisible(true);
                pack();
                return;
            }
            disetujui = true;
            dispose();
        });
        bawah.add(ya);
        kartu.add(bawah, BorderLayout.SOUTH);

        setContentPane(kartu);
        getRootPane().setDefaultButton(ya);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        pack();
        setSize(Math.max(LEBAR, getWidth()), getHeight());
        if (!tembus && bisaBentuk()) {
            setShape(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), SUDUT, SUDUT));
        }
        setLocationRelativeTo(induk);
        // fokus ke kolom isian pertama kalau ada
        if (isi != null)
            SwingUtilities.invokeLater(() -> fokusPertama(isi));
    }

    // =====================================================================
    // API yang dipakai aplikasi
    // =====================================================================

    /** Dialog ya/tidak. Mengembalikan true kalau pengguna menekan tombol aksi. */
    public static boolean konfirmasi(Component induk, String judul, String pesan, Nada nada, String teksYa) {
        return tampil(induk, judul, pesan, nada, null, null, teksYa, "Batal", null);
    }

    /**
     * Dialog berisi formulir. periksa boleh null. Kalau periksa mengembalikan teks,
     * dialog tidak ditutup.
     */
    public static boolean formulir(Component induk, String judul, String pesan, Ikon.Jenis ikon, JComponent isi,
            String teksYa, Supplier<String> periksa) {
        return tampil(induk, judul, pesan, Nada.INFO, ikon, isi, teksYa, "Batal", periksa);
    }

    /** Pemberitahuan dengan satu tombol. */
    public static void info(Component induk, String judul, String pesan, Nada nada) {
        tampil(induk, judul, pesan, nada, null, null, "Mengerti", null, null);
    }

    private static boolean tampil(Component induk, String judul, String pesan, Nada nada, Ikon.Jenis ikon,
            JComponent isi, String teksYa, String teksBatal, Supplier<String> periksa) {
        Window w = induk == null ? null
                : (induk instanceof Window ? (Window) induk : SwingUtilities.getWindowAncestor(induk));
        KotakDialog d = new KotakDialog(w, judul, pesan, nada, ikon, isi, teksYa, teksBatal, periksa);
        d.setVisible(true); // modal: berhenti di sini sampai ditutup
        return d.disetujui;
    }

    // =====================================================================
    // Pembantu formulir
    // =====================================================================

    /**
     * Susunan vertikal: label kecil tebal di atas komponennya, jarak antar-kolom
     * rapi.
     */
    public static class Formulir extends JPanel {
        public Formulir() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }

        public Formulir kolom(String label, JComponent komponen) {
            if (getComponentCount() > 0)
                add(Box.createVerticalStrut(14));
            JLabel l = Tema.label(label, Font.BOLD, 13, Tema.TEKS);
            l.setAlignmentX(0f);
            l.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 0));
            add(l);
            return tambah(komponen);
        }

        public Formulir tambah(JComponent komponen) {
            komponen.setAlignmentX(0f);
            komponen.setMaximumSize(new Dimension(Integer.MAX_VALUE, komponen.getPreferredSize().height));
            add(komponen);
            return this;
        }

        public Formulir jarak(int tinggi) {
            add(Box.createVerticalStrut(tinggi));
            return this;
        }

        /** Catatan kecil abu-abu, misalnya keterangan tambahan di bawah kolom. */
        public Formulir catatan(String teks) {
            add(Box.createVerticalStrut(12));
            JLabel l = Tema.label(html(teks, LEBAR - 60), Font.PLAIN, 12, Tema.PUDAR);
            l.setAlignmentX(0f);
            l.setIcon(new Ikon(Ikon.Jenis.JAM, 14, Tema.PUDAR));
            l.setIconTextGap(8);
            add(l);
            return this;
        }
    }

    // =====================================================================
    // Bagian dalam
    // =====================================================================

    /** Ikon di dalam lingkaran berwarna muda, seperti dialog aplikasi SaaS. */
    private static class Lingkaran extends JComponent {
        private final Ikon ikon;
        private final Color warna;

        Lingkaran(Ikon.Jenis jenis, Color warna) {
            this.ikon = new Ikon(jenis, 20, warna);
            this.warna = warna;
            setPreferredSize(new Dimension(40, 40));
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            g2.setColor(Tema.muda(warna, 0.12));
            g2.fillOval(0, 0, 40, 40);
            g2.dispose();
            ikon.paintIcon(this, g, 10, 10);
        }
    }

    private static String html(String teks, int lebar) {
        String aman = teks.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html><div style='width:" + lebar + "px'>" + aman + "</div></html>";
    }

    /**
     * Karena dialog tanpa bingkai OS, bagian kepala dipakai sebagai pegangan untuk
     * menggeser.
     */
    private void geser(JComponent pegangan) {
        Point[] awal = new Point[1];
        pegangan.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                awal[0] = e.getPoint();
            }
        });
        pegangan.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                Point p = getLocation();
                setLocation(p.x + e.getX() - awal[0].x, p.y + e.getY() - awal[0].y);
            }
        });
    }

    private static boolean fokusPertama(Component c) {
        if (c instanceof Isian || c instanceof Pilihan || c instanceof Radio) {
            c.requestFocusInWindow();
            return true;
        }
        if (c instanceof java.awt.Container) {
            for (Component anak : ((java.awt.Container) c).getComponents()) {
                if (fokusPertama(anak))
                    return true;
            }
        }
        return false;
    }

    private static GraphicsDevice layar() {
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
    }

    private static boolean bisaTembus() {
        try {
            return layar().isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean bisaBentuk() {
        try {
            return layar().isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT);
        } catch (Exception e) {
            return false;
        }
    }
}