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

/** Kartu statistik: ikon berlatar warna muda, judul kecil, angka besar, dan keterangan. */
public class KartuAngka extends Kartu {

    private final JLabel angka;
    private final JLabel keterangan;

    public KartuAngka(String judul, String keterangan, Ikon.Jenis ikon, Color warna) {
        super(new BorderLayout(14, 0), 18);
        this.angka = Tema.label("0", Font.BOLD, 30, Tema.TEKS);
        this.keterangan = Tema.label(keterangan, Font.PLAIN, 12, Tema.PUDAR);

        JPanel teks = new JPanel(new BorderLayout(0, 2));
        teks.setOpaque(false);
        teks.add(Tema.label(judul, Font.BOLD, 13, Tema.TEKS_2), BorderLayout.NORTH);
        teks.add(angka, BorderLayout.CENTER);
        teks.add(this.keterangan, BorderLayout.SOUTH);

        JPanel kiri = new JPanel(new BorderLayout());
        kiri.setOpaque(false);
        kiri.add(new KotakIkon(ikon, warna), BorderLayout.NORTH);
        add(kiri, BorderLayout.WEST);
        add(teks, BorderLayout.CENTER);
    }

    public void atur(String nilai) {
        angka.setText(nilai);
    }

    public void atur(String nilai, Color warna) {
        angka.setText(nilai);
        angka.setForeground(warna);
    }

    public void keterangan(String teks) {
        keterangan.setText(teks);
    }

    /** Kotak bulat berwarna muda berisi ikon. */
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
            g2.setColor(Tema.muda(warna, 0.12));
            g2.fillRoundRect(0, 0, 42, 42, 12, 12);
            new Ikon(ikon, 20, warna).paintIcon(this, g2, 11, 11);
            g2.dispose();
        }
    }
}
