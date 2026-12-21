package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.Path2D;

// dropdown yang tampilannya disamakan dengan kelas Isian
// sudutnya bulat, bingkainya berwarna utama saat fokus, dan panahnya digambar tipis
public class Pilihan extends JComboBox<String> {

    public Pilihan() {
        // tampilan bawaan JComboBox diganti dengan kelas Tampilan di bawah
        setUI(new Tampilan());
        setOpaque(false);
        setFont(Tema.huruf(Font.PLAIN, 15));
        setForeground(Tema.TEKS);
        setBackground(Tema.PERMUKAAN);
        setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 6));
        // kursor berubah jadi tangan supaya terlihat bisa diklik
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // daftar pilihan maksimal menampilkan 8 baris, sisanya digulir
        setMaximumRowCount(8);

        // mengatur cara setiap pilihan digambar
        setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean dipilih,
                    boolean fokus) {
                // parameter fokus sengaja diisi false supaya garis fokus bawaan Swing tidak
                // muncul
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, dipilih, false);
                l.setFont(Tema.huruf(Font.PLAIN, 14));
                if (index < 0) {
                    // index -1 berarti nilai yang tampil di kotak saat dropdown tertutup
                    l.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
                    l.setOpaque(false);
                    l.setForeground(Tema.TEKS);
                } else {
                    // baris di dalam daftar, baris yang disorot diberi latar warna utama yang muda
                    l.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
                    l.setOpaque(true);
                    l.setBackground(dipilih ? Tema.muda(Tema.UTAMA, 0.10) : Tema.PERMUKAAN);
                    l.setForeground(dipilih ? Tema.UTAMA : Tema.TEKS);
                }
                return l;
            }
        });

        // gambar ulang setiap fokus berubah supaya warna bingkainya ikut berganti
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
        // dianggap fokus juga ketika daftar pilihannya sedang terbuka
        boolean fokus = hasFocus() || isPopupVisible();

        // saat fokus, ada garis tebal transparan di sekeliling kotak sebagai efek
        // cahaya
        if (fokus) {
            g2.setColor(Tema.muda(Tema.UTAMA, 0.18));
            g2.setStroke(new BasicStroke(4f));
            g2.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
        }

        // latar putih kotak
        g2.setColor(Tema.PERMUKAAN);
        g2.fillRoundRect(2, 2, w - 5, h - 5, 10, 10);

        // bingkai tipis, berwarna utama kalau fokus dan abu kalau tidak
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(fokus ? Tema.UTAMA : Tema.GARIS_TEBAL);
        g2.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
        g2.dispose();
        super.paintComponent(g);
    }

    // pengatur tampilan khusus untuk Pilihan, turunan dari tampilan dasar JComboBox
    private static class Tampilan extends BasicComboBoxUI {

        // tombol panah di kanan diganti dengan panah tipis berbentuk huruf V
        @Override
        protected JButton createArrowButton() {
            JButton b = new JButton() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    Tema.halus(g2);
                    // titik tengah panah, digeser 2 px ke kiri supaya tidak terlalu mepet ke tepi
                    // kanan
                    int cx = getWidth() / 2 - 2, cy = getHeight() / 2;
                    Path2D p = new Path2D.Double();
                    p.moveTo(cx - 5, cy - 2.5);
                    p.lineTo(cx, cy + 2.5);
                    p.lineTo(cx + 5, cy - 2.5);
                    g2.setColor(Tema.TEKS_2);
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(p);
                    g2.dispose();
                }
            };
            // bingkai dan latar tombol bawaan dihilangkan, jadi yang terlihat hanya
            // panahnya
            b.setBorder(BorderFactory.createEmptyBorder());
            b.setContentAreaFilled(false);
            // tombol panah tidak perlu menerima fokus, cukup kotak dropdown-nya saja
            b.setFocusable(false);
            b.setPreferredSize(new Dimension(30, 10));
            return b;
        }

        // sengaja dikosongkan karena latarnya sudah digambar di Pilihan.paintComponent
        // kalau tidak dikosongkan, Swing akan menimpa latar bulat dengan kotak biasa
        @Override
        public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
        }

        // daftar pilihan yang muncul ke bawah, diberi garis tepi tipis dan latar putih
        @Override
        protected ComboPopup createPopup() {
            BasicComboPopup p = new BasicComboPopup(comboBox) {
                @Override
                protected void configurePopup() {
                    super.configurePopup();
                    // garis tepi abu ditambah jarak 4 px di atas dan bawah daftar
                    setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(Tema.GARIS_TEBAL),
                            BorderFactory.createEmptyBorder(4, 0, 4, 0)));
                    setBackground(Tema.PERMUKAAN);
                }
            };
            ((JComponent) p.getList()).setBorder(BorderFactory.createEmptyBorder());
            p.getList().setBackground(Tema.PERMUKAAN);
            return p;
        }
    }
}