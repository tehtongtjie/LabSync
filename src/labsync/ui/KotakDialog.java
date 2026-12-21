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

// dialog buatan sendiri sebagai pengganti JOptionPane supaya tampilannya sama dengan tema LabSync
// bentuknya kartu putih bersudut bulat, ada ikon berwarna di kiri judul, dan pesan error tampil di dalam dialog
// tombol Enter untuk setuju, Esc untuk batal, dan dialog bisa digeser dengan menyeret bagian atasnya
public class KotakDialog extends JDialog {

    // jenis dialog, menentukan warna ikon, bentuk ikon, dan warna tombol aksinya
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
    // lebar minimal dialog dalam piksel
    private static final int LEBAR = 440;

    // bernilai true kalau pengguna menekan tombol aksi, bukan Batal atau Esc
    private boolean disetujui = false;
    // label untuk pesan error, disembunyikan sampai ada isian yang salah
    private final JLabel galat = Tema.label(" ", Font.PLAIN, 13, Tema.BAHAYA);

    private KotakDialog(Window induk, String judul, String pesan, Nada nada, Ikon.Jenis ikonKhusus,
            JComponent isi, String teksYa, String teksBatal, Supplier<String> periksa) {
        // modal, jadi jendela di belakangnya tidak bisa diklik selama dialog terbuka
        super(induk, judul, ModalityType.APPLICATION_MODAL);
        // bingkai bawaan Windows dihilangkan supaya dialog bisa dibuat bersudut bulat
        setUndecorated(true);
        // kalau sistem mendukung jendela transparan, latar jendela dibuat bening
        // sehingga yang terlihat hanya kartu bulatnya
        boolean tembus = bisaTembus();
        if (tembus)
            setBackground(new Color(0, 0, 0, 0));

        // panel utama berbentuk kartu putih dengan garis tepi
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

        // bagian kepala, berisi ikon dalam lingkaran lalu judul dan pesan di kanannya
        JPanel kepala = new JPanel(new BorderLayout(14, 0));
        kepala.setOpaque(false);
        // ikon khusus dipakai kalau ada, kalau tidak memakai ikon bawaan dari nada
        kepala.add(new Lingkaran(ikonKhusus != null ? ikonKhusus : nada.ikon, nada.warna), BorderLayout.WEST);
        JPanel teks = new JPanel();
        teks.setOpaque(false);
        teks.setLayout(new BoxLayout(teks, BoxLayout.Y_AXIS));
        JLabel lJudul = Tema.label(judul, Font.BOLD, 17, Tema.TEKS);
        lJudul.setAlignmentX(0f);
        teks.add(lJudul);
        // pesan hanya ditambahkan kalau ada isinya
        if (pesan != null && !pesan.isEmpty()) {
            teks.add(Box.createVerticalStrut(5));
            // dibungkus html supaya pesan panjang otomatis turun ke baris berikutnya
            JLabel lPesan = Tema.label(html(pesan, LEBAR - 120), Font.PLAIN, 14, Tema.TEKS_2);
            lPesan.setAlignmentX(0f);
            teks.add(lPesan);
        }
        kepala.add(teks, BorderLayout.CENTER);
        kartu.add(kepala, BorderLayout.NORTH);
        // bagian kepala dijadikan pegangan untuk menggeser dialog
        geser(kepala);

        // bagian tengah, berisi formulir (kalau ada) dan baris pesan error di bawahnya
        JPanel tengah = new JPanel(new BorderLayout(0, 8));
        tengah.setOpaque(false);
        if (isi != null) {
            isi.setOpaque(false);
            tengah.add(isi, BorderLayout.CENTER);
        }
        galat.setIcon(null);
        galat.setVisible(false);
        tengah.add(galat, BorderLayout.SOUTH);
        // bagian tengah hanya dipasang kalau ada formulir atau ada pemeriksaan isian
        if (isi != null || periksa != null)
            kartu.add(tengah, BorderLayout.CENTER);

        // bagian bawah, tombol Batal dan tombol aksi disusun rata kanan
        JPanel bawah = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bawah.setOpaque(false);
        Tombol ya = new Tombol(teksYa, nada.gayaTombol);
        // tombol Batal tidak dibuat untuk dialog info yang cukup satu tombol
        if (teksBatal != null) {
            Tombol batal = new Tombol(teksBatal, Tombol.Gaya.SEKUNDER);
            batal.addActionListener(e -> dispose());
            bawah.add(batal);
        }
        ya.addActionListener(e -> {
            // isian diperiksa dulu, kalau ada yang salah dialog tidak ditutup dan pesan
            // errornya ditampilkan
            String salah = periksa == null ? null : periksa.get();
            if (salah != null) {
                galat.setText(salah);
                galat.setIcon(new Ikon(Ikon.Jenis.PERINGATAN, 15, Tema.BAHAYA));
                galat.setIconTextGap(8);
                galat.setVisible(true);
                // ukuran dialog dihitung ulang karena ada baris error yang baru muncul
                pack();
                return;
            }
            disetujui = true;
            dispose();
        });
        bawah.add(ya);
        kartu.add(bawah, BorderLayout.SOUTH);

        setContentPane(kartu);
        // tombol Enter langsung menekan tombol aksi
        getRootPane().setDefaultButton(ya);
        // tombol Esc menutup dialog sama seperti menekan Batal
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        pack();
        setSize(Math.max(LEBAR, getWidth()), getHeight());
        // kalau jendela tidak bisa transparan, bentuk jendelanya dipotong bulat sebagai
        // gantinya
        if (!tembus && bisaBentuk()) {
            setShape(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), SUDUT, SUDUT));
        }
        // dialog muncul di tengah jendela induknya
        setLocationRelativeTo(induk);
        // kursor langsung diarahkan ke kolom isian pertama supaya pengguna bisa
        // langsung mengetik
        if (isi != null)
            SwingUtilities.invokeLater(() -> fokusPertama(isi));
    }

    // =====================================================================
    // method yang dipanggil dari aplikasi
    // =====================================================================

    // dialog konfirmasi ya atau batal, hasilnya true kalau pengguna menekan tombol
    // aksi
    public static boolean konfirmasi(Component induk, String judul, String pesan, Nada nada, String teksYa) {
        return tampil(induk, judul, pesan, nada, null, null, teksYa, "Batal", null);
    }

    // dialog yang berisi formulir, parameter periksa boleh null
    // kalau periksa mengembalikan teks error, dialog tetap terbuka sampai isiannya
    // benar
    public static boolean formulir(Component induk, String judul, String pesan, Ikon.Jenis ikon, JComponent isi,
            String teksYa, Supplier<String> periksa) {
        return tampil(induk, judul, pesan, Nada.INFO, ikon, isi, teksYa, "Batal", periksa);
    }

    // pemberitahuan biasa dengan satu tombol Mengerti
    public static void info(Component induk, String judul, String pesan, Nada nada) {
        tampil(induk, judul, pesan, nada, null, null, "Mengerti", null, null);
    }

    private static boolean tampil(Component induk, String judul, String pesan, Nada nada, Ikon.Jenis ikon,
            JComponent isi, String teksYa, String teksBatal, Supplier<String> periksa) {
        // mencari jendela induk dari komponen yang memanggil dialog
        Window w = induk == null ? null
                : (induk instanceof Window ? (Window) induk : SwingUtilities.getWindowAncestor(induk));
        KotakDialog d = new KotakDialog(w, judul, pesan, nada, ikon, isi, teksYa, teksBatal, periksa);
        // karena dialognya modal, program berhenti di baris ini sampai dialog ditutup
        d.setVisible(true);
        return d.disetujui;
    }

    // =====================================================================
    // pembantu untuk menyusun formulir
    // =====================================================================

    // panel formulir yang disusun dari atas ke bawah, setiap kolom punya label
    // tebal di atasnya
    public static class Formulir extends JPanel {
        public Formulir() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }

        // menambahkan satu kolom lengkap dengan labelnya
        public Formulir kolom(String label, JComponent komponen) {
            // jarak antarkolom, kolom pertama tidak perlu diberi jarak
            if (getComponentCount() > 0)
                add(Box.createVerticalStrut(14));
            JLabel l = Tema.label(label, Font.BOLD, 13, Tema.TEKS);
            l.setAlignmentX(0f);
            l.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 0));
            add(l);
            return tambah(komponen);
        }

        // menambahkan komponen tanpa label
        public Formulir tambah(JComponent komponen) {
            komponen.setAlignmentX(0f);
            // lebar boleh mengikuti dialog, tetapi tinggi dikunci supaya kolom tidak ikut
            // memanjang
            komponen.setMaximumSize(new Dimension(Integer.MAX_VALUE, komponen.getPreferredSize().height));
            add(komponen);
            return this;
        }

        // menambahkan ruang kosong dengan tinggi tertentu
        public Formulir jarak(int tinggi) {
            add(Box.createVerticalStrut(tinggi));
            return this;
        }

        // catatan kecil berwarna abu, misalnya keterangan tambahan di bawah kolom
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
    // bagian dalam yang hanya dipakai kelas ini
    // =====================================================================

    // ikon di dalam lingkaran berwarna muda yang tampil di kiri judul dialog
    private static class Lingkaran extends JComponent {
        private final Ikon ikon;
        private final Color warna;

        Lingkaran(Ikon.Jenis jenis, Color warna) {
            this.ikon = new Ikon(jenis, 20, warna);
            this.warna = warna;
            setPreferredSize(new Dimension(40, 40));
        }

        // ukurannya dikunci 40x40 supaya lingkaran tidak ikut melar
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
            // ikon 20 px digambar mulai dari titik 10 supaya pas di tengah lingkaran
            ikon.paintIcon(this, g, 10, 10);
        }
    }

    // mengubah teks biasa menjadi html dengan lebar tertentu supaya bisa turun
    // baris otomatis
    // karakter & < > diubah dulu agar tidak terbaca sebagai tag html, dan \n
    // diganti <br>
    private static String html(String teks, int lebar) {
        String aman = teks.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html><div style='width:" + lebar + "px'>" + aman + "</div></html>";
    }

    // dialog tidak punya bingkai dari OS, jadi bagian kepala dipakai sebagai
    // pegangan untuk menggeser
    private void geser(JComponent pegangan) {
        // memakai array supaya nilainya bisa diubah dari dalam kelas anonim
        Point[] awal = new Point[1];
        // mencatat posisi mouse saat mulai ditekan
        pegangan.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                awal[0] = e.getPoint();
            }
        });
        // selama mouse diseret, dialog dipindah sejauh pergeseran mouse
        pegangan.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                Point p = getLocation();
                setLocation(p.x + e.getX() - awal[0].x, p.y + e.getY() - awal[0].y);
            }
        });
    }

    // mencari kolom isian pertama di dalam formulir lalu memberinya fokus
    // pencarian dilakukan secara rekursif karena kolomnya bisa berada di dalam
    // panel lain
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

    // layar utama komputer, dipakai untuk mengecek kemampuan tampilan jendela
    private static GraphicsDevice layar() {
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
    }

    // mengecek apakah sistem mendukung jendela dengan latar transparan
    // kalau pengecekan gagal, dianggap tidak mendukung supaya dialog tetap bisa
    // tampil
    private static boolean bisaTembus() {
        try {
            return layar().isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        } catch (Exception e) {
            return false;
        }
    }

    // mengecek apakah sistem mendukung jendela dengan bentuk selain persegi
    private static boolean bisaBentuk() {
        try {
            return layar().isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT);
        } catch (Exception e) {
            return false;
        }
    }
}