package labsync.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

// kotak bulat berisi kode barang, dipakai sebagai pengganti foto barang
// setiap kode selalu mendapat warna yang sama, jadi barang yang sama mudah dikenali
public class KotakKode extends JComponent {

    // daftar warna yang bisa dipakai, warna untuk tiap kode dipilih dari sini
    private static final Color[] PILIHAN = { Tema.UTAMA, Tema.INFO, new Color(13, 148, 136), new Color(192, 38, 211),
            new Color(234, 88, 12), new Color(2, 132, 199), new Color(101, 163, 13), new Color(219, 39, 119) };

    private final String teks;
    private final Color warna;
    private final int ukuran;

    public KotakKode(String teks, int ukuran) {
        this.teks = teks;
        this.ukuran = ukuran;
        // warna dipilih dari hashCode teks, jadi kode yang sama pasti menghasilkan
        // warna yang sama
        this.warna = PILIHAN[Math.floorMod(teks.hashCode(), PILIHAN.length)];
        // ukuran dikunci persegi supaya kotaknya tidak gepeng
        setPreferredSize(new Dimension(ukuran, ukuran));
        setMinimumSize(new Dimension(ukuran, ukuran));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        // posisi y dihitung supaya kotak berada di tengah kalau komponennya lebih
        // tinggi dari kotak
        int s = ukuran, y = (getHeight() - s) / 2;

        // latar kotak memakai warna kode yang dibuat jauh lebih muda
        g2.setColor(Tema.muda(warna, 0.12));
        g2.fillRoundRect(0, y, s, s, 12, 12);

        // huruf diperkecil kalau kodenya lebih dari 3 karakter supaya tetap muat di
        // dalam kotak
        g2.setColor(warna);
        g2.setFont(Tema.huruf(Font.BOLD, teks.length() > 3 ? s / 4 : s / 3));
        // teks diletakkan tepat di tengah kotak, baik mendatar maupun tegak
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(teks, (s - fm.stringWidth(teks)) / 2, y + (s - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }
}