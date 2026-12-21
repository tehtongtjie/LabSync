package labsync.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;

// batang tipis untuk menampilkan sisa stok barang
// hijau kalau stok masih banyak, oranye kalau menipis, merah kalau habis
public class BatangStok extends JComponent {

    private int ada;
    // nilai awal 1 supaya tidak terjadi pembagian dengan nol saat digambar
    private int total = 1;

    public BatangStok() {
        // tinggi batang dibuat tetap 6 px, lebarnya boleh melebar mengikuti panel
        setPreferredSize(new Dimension(100, 6));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
    }

    // mengubah jumlah stok lalu menggambar ulang batangnya
    public void atur(int ada, int total) {
        this.ada = ada;
        this.total = Math.max(total, 1);
        repaint();
    }

    // menentukan warna batang sesuai sisa stok, sepertiga ke bawah dianggap menipis
    public static Color warnaUntuk(int ada, int total) {
        if (ada <= 0)
            return Tema.BAHAYA;
        if (ada * 3 <= total)
            return Tema.PERINGATAN;
        return Tema.SUKSES;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int h = getHeight();

        // latar batang berwarna abu sebagai tempat stok penuh
        g2.setColor(Tema.HOVER);
        g2.fillRoundRect(0, 0, getWidth(), h, h, h);

        // panjang isi sebanding dengan stok yang ada, dibatasi antara 0 sampai total
        int isi = (int) Math.round(getWidth() * Math.max(0, Math.min(ada, total)) / (double) total);
        if (isi > 0) {
            g2.setColor(warnaUntuk(ada, total));
            // minimal selebar tingginya supaya ujung bulatnya tetap terlihat walau stok
            // sedikit
            g2.fillRoundRect(0, 0, Math.max(isi, h), h, h, h);
        }
        g2.dispose();
    }
}