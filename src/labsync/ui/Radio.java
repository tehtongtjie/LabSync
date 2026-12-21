package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JRadioButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

// pilihan radio berbentuk kartu, jadi seluruh barisnya bisa diklik, bukan hanya lingkarannya
// garis tepi dan latarnya berubah warna utama saat terpilih
// kelas ini tetap turunan JRadioButton, jadi masih bisa dimasukkan ke ButtonGroup seperti biasa
public class Radio extends JRadioButton {

    // bernilai true selama kursor mouse berada di atas kartu
    private boolean diatas = false;

    public Radio(String teks, boolean terpilih) {
        super(teks, terpilih);
        // latar dan garis fokus bawaan dimatikan karena kartunya digambar sendiri di
        // paintComponent
        setOpaque(false);
        setContentAreaFilled(false);
        setFocusPainted(false);
        setFont(Tema.huruf(Font.PLAIN, 14));
        setForeground(Tema.TEKS);
        setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));
        // jarak antara lingkaran radio dan teksnya
        setIconTextGap(12);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        // lingkaran radio bawaan diganti dengan Bulatan buatan sendiri
        // ikon saat mouse di atasnya dibuat sama supaya tidak memakai ikon bawaan Swing
        setIcon(new Bulatan(false));
        setSelectedIcon(new Bulatan(true));
        setRolloverIcon(new Bulatan(false));
        setRolloverSelectedIcon(new Bulatan(true));

        // gambar ulang saat status terpilih berubah, termasuk saat radio lain di grup
        // yang sama diklik
        addItemListener(e -> repaint());

        // mencatat apakah mouse sedang di atas kartu untuk efek hover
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
        Tema.halus(g2);
        int w = getWidth() - 1, h = getHeight() - 1;
        boolean pilih = isSelected();

        // latar kartu: warna utama yang sangat muda kalau terpilih, abu kalau di-hover,
        // putih kalau biasa
        g2.setColor(pilih ? Tema.muda(Tema.UTAMA, 0.06) : diatas ? Tema.HOVER : Tema.PERMUKAAN);
        g2.fillRoundRect(0, 0, w, h, 10, 10);

        // garis tepi, lebih tebal dan berwarna utama saat terpilih
        g2.setColor(pilih ? Tema.UTAMA : Tema.GARIS_TEBAL);
        g2.setStroke(new BasicStroke(pilih ? 1.5f : 1f));
        g2.drawRoundRect(0, 0, w, h, 10, 10);

        // garis fokus buatan sendiri, muncul saat radio dipilih lewat tombol Tab di
        // keyboard
        if (isFocusOwner()) {
            g2.setColor(Tema.muda(Tema.UTAMA, 0.25));
            g2.setStroke(new BasicStroke(3f));
            g2.drawRoundRect(1, 1, w - 2, h - 2, 10, 10);
        }
        g2.dispose();

        // lingkaran radio dan teks digambar setelah kartunya selesai
        super.paintComponent(g);
    }

    // lingkaran radio ukuran 18 px
    // kalau belum dipilih berupa lingkaran kosong bergaris abu
    // kalau sudah dipilih berupa lingkaran warna utama dengan titik putih di
    // tengahnya
    private static class Bulatan implements Icon {
        private final boolean penuh;

        Bulatan(boolean penuh) {
            this.penuh = penuh;
        }

        @Override
        public int getIconWidth() {
            return 18;
        }

        @Override
        public int getIconHeight() {
            return 18;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            if (penuh) {
                // lingkaran penuh lalu titik putih 6 px di tengahnya
                g2.setColor(Tema.UTAMA);
                g2.fillOval(x, y, 18, 18);
                g2.setColor(Color.WHITE);
                g2.fillOval(x + 6, y + 6, 6, 6);
            } else {
                // latar putih lalu garis lingkaran abu
                g2.setColor(Tema.PERMUKAAN);
                g2.fillOval(x, y, 17, 17);
                g2.setColor(Tema.GARIS_TEBAL);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(x + 1, y + 1, 16, 16);
            }
            g2.dispose();
        }
    }
}