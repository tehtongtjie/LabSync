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

// pilihan bersegmen yang bentuknya seperti deretan tab kecil, dipakai untuk memilih lab
// segmen yang aktif tampil putih, sisanya menyatu dengan latar abu
public class Segmen extends JPanel {

    private final List<Bagian> bagian = new ArrayList<>();
    // nomor urut segmen yang sedang dipilih, dimulai dari 0
    private int terpilih = 0;
    // aksi yang dijalankan saat pengguna mengganti pilihan, menerima nomor segmen
    // yang diklik
    private final IntConsumer saatBerubah;

    public Segmen(String[] pilihan, IntConsumer saatBerubah) {
        super(new FlowLayout(FlowLayout.LEFT, 4, 4));
        this.saatBerubah = saatBerubah;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        // setiap teks pilihan dibuatkan satu segmen
        for (int i = 0; i < pilihan.length; i++) {
            Bagian b = new Bagian(i, pilihan[i]);
            bagian.add(b);
            add(b);
        }
    }

    // mengambil nomor segmen yang sedang dipilih
    public int terpilih() {
        return terpilih;
    }

    // memilih segmen dari kode tanpa menjalankan saatBerubah
    // repaint pada panel ini ikut menggambar ulang semua segmen di dalamnya
    public void pilih(int i) {
        terpilih = i;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        // latar abu bersudut bulat yang menjadi wadah semua segmen
        g2.setColor(Tema.HOVER);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
        g2.dispose();
        super.paintComponent(g);
    }

    // satu segmen di dalam deretan pilihan
    private class Bagian extends JComponent {
        final int indeks;
        final String teks;

        Bagian(int indeks, String teks) {
            this.indeks = indeks;
            this.teks = teks;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            // lebar dihitung dengan huruf tebal supaya ukuran segmen tidak berubah saat
            // dipilih
            // ditambah 30 px sebagai jarak kiri dan kanan teks
            FontMetrics fm = getFontMetrics(Tema.huruf(Font.BOLD, 13));
            setPreferredSize(new Dimension(fm.stringWidth(teks) + 30, 34));
            // saat diklik, segmen ini menjadi aktif lalu aplikasi diberi tahu nomor
            // segmennya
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
            // segmen aktif digambar sebagai kotak putih dengan bayangan tipis di bawahnya
            if (aktif) {
                g2.setColor(new Color(15, 23, 42, 14));
                g2.fillRoundRect(0, 1, getWidth(), getHeight() - 1, 10, 10);
                g2.setColor(Tema.PERMUKAAN);
                g2.fillRoundRect(0, 0, getWidth(), getHeight() - 2, 10, 10);
            }
            // teks segmen aktif dibuat tebal dan lebih gelap daripada segmen lain
            g2.setFont(Tema.huruf(aktif ? Font.BOLD : Font.PLAIN, 13));
            g2.setColor(aktif ? Tema.TEKS : Tema.TEKS_2);
            // teks diletakkan tepat di tengah segmen
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(teks, (getWidth() - fm.stringWidth(teks)) / 2,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}