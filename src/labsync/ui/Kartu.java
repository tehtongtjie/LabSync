package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;

// panel putih bersudut bulat dengan garis tepi tipis, dipakai sebagai wadah konten di semua halaman
// kartu bisa diberi warna sorot, misalnya berkedip sebentar saat stok barang berubah
public class Kartu extends JPanel {

    // warna sorot saat ini, null berarti kartu tampil putih biasa
    private Color sorot = null;

    // jarak isi ke tepi kartu bawaannya 20 px
    public Kartu(LayoutManager layout) {
        this(layout, 20);
    }

    public Kartu(LayoutManager layout, int padding) {
        super(layout);
        // latar bawaan dimatikan karena bentuk kartu digambar sendiri di paintComponent
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    // memberi warna sorot yang menetap, isi null untuk mengembalikan kartu jadi
    // putih
    public void tandai(Color warna) {
        sorot = warna;
        repaint();
    }

    // memberi warna sorot sebentar, setelah 900 ms kartu kembali putih dengan
    // sendirinya
    public void kedip(Color warna) {
        sorot = warna;
        repaint();
        // Timer milik Swing dipakai supaya perubahan tampilan tetap berjalan di thread
        // GUI
        Timer t = new Timer(900, e -> {
            sorot = null;
            repaint();
        });
        // timer cukup berjalan sekali, tidak diulang
        t.setRepeats(false);
        t.start();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        // tinggi dikurangi sedikit untuk memberi ruang bayangan di bagian bawah
        int w = getWidth() - 1, h = getHeight() - 3;

        // bayangan tipis yang digeser 2 px ke bawah supaya kartu terlihat sedikit
        // timbul
        g2.setColor(new Color(15, 23, 42, 8));
        g2.fillRoundRect(0, 2, w, h, 14, 14);

        // latar kartu, putih biasa atau warna sorot yang dibuat sangat muda
        g2.setColor(sorot != null ? Tema.muda(sorot, 0.08) : Tema.PERMUKAAN);
        g2.fillRoundRect(0, 0, w, h, 14, 14);

        // garis tepi, lebih tebal dan berwarna saat sedang disorot
        g2.setColor(sorot != null ? sorot : Tema.GARIS);
        g2.setStroke(new BasicStroke(sorot != null ? 2f : 1f));
        g2.drawRoundRect(0, 0, w, h, 14, 14);
        g2.dispose();

        // isi kartu digambar setelah latarnya selesai
        super.paintComponent(g);
    }
}