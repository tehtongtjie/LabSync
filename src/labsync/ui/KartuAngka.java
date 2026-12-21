package labsync.ui;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;

// kartu ringkasan angka di dashboard, misalnya jumlah barang yang sedang dipinjam
// isinya ikon di kiri, lalu judul kecil, angka besar, dan keterangan di sebelah kanannya
public class KartuAngka extends Kartu {

    private final JLabel angka;
    private final JLabel keterangan;

    public KartuAngka(String judul, String keterangan, Ikon.Jenis ikon, Color warna) {
        super(new BorderLayout(14, 0), 18);
        // angka awal 0, nanti diganti setelah data dari server diterima
        this.angka = Tema.label("0", Font.BOLD, 30, Tema.TEKS);
        this.keterangan = Tema.label(keterangan, Font.PLAIN, 12, Tema.PUDAR);

        // bagian teks disusun dari atas ke bawah: judul, angka, keterangan
        JPanel teks = new JPanel(new BorderLayout(0, 2));
        teks.setOpaque(false);
        teks.add(Tema.label(judul, Font.BOLD, 13, Tema.TEKS_2), BorderLayout.NORTH);
        teks.add(angka, BorderLayout.CENTER);
        teks.add(this.keterangan, BorderLayout.SOUTH);

        // ikon ditaruh di NORTH supaya tetap di atas dan tidak ikut melar setinggi
        // kartu
        JPanel kiri = new JPanel(new BorderLayout());
        kiri.setOpaque(false);
        kiri.add(new KotakIkon(ikon, warna), BorderLayout.NORTH);
        add(kiri, BorderLayout.WEST);
        add(teks, BorderLayout.CENTER);
    }

    // mengganti angka yang ditampilkan
    public void atur(String nilai) {
        angka.setText(nilai);
    }

    // mengganti angka sekaligus warnanya, misalnya merah kalau ada yang bermasalah
    public void atur(String nilai, Color warna) {
        angka.setText(nilai);
        angka.setForeground(warna);
    }

    // mengganti teks keterangan di bawah angka
    public void keterangan(String teks) {
        keterangan.setText(teks);
    }

    // kotak kecil bersudut bulat dengan latar warna muda dan ikon di tengahnya
    public static class KotakIkon extends JComponent {
        private final Ikon.Jenis ikon;
        private final Color warna;

        public KotakIkon(Ikon.Jenis ikon, Color warna) {
            this.ikon = ikon;
            this.warna = warna;
            setPreferredSize(new Dimension(42, 42));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            // latar memakai warna ikon yang dibuat jauh lebih muda
            g2.setColor(Tema.muda(warna, 0.12));
            g2.fillRoundRect(0, 0, 42, 42, 12, 12);
            // ikon 20 px digambar mulai dari titik 11 supaya pas di tengah kotak 42 px
            new Ikon(ikon, 20, warna).paintIcon(this, g2, 11, 11);
            g2.dispose();
        }
    }
}