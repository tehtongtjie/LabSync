package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;

/** Pesan berwarna (berhasil / gagal / peringatan / info). Hilang sendiri setelah beberapa detik kecuali diminta tetap. */
public class Notifikasi extends JPanel {

    private final JLabel teks = Tema.label(" ", Font.BOLD, 14, Tema.TEKS);
    private Color warna = null;
    private final Timer pudar;

    public Notifikasi() {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 16));
        add(teks, BorderLayout.CENTER);
        pudar = new Timer(7000, e -> sembunyi());
        pudar.setRepeats(false);
        sembunyi();
    }

    public void tampil(String pesan, Color warna) {
        tampil(pesan, warna, false);
    }

    public void tampil(String pesan, Color warna, boolean tetap) {
        this.warna = warna;
        Ikon.Jenis jenis = warna == Tema.SUKSES ? Ikon.Jenis.SETUJU
                : warna == Tema.BAHAYA ? Ikon.Jenis.LARANG
                : warna == Tema.PERINGATAN ? Ikon.Jenis.PERINGATAN : Ikon.Jenis.PETIR;
        teks.setIcon(new Ikon(jenis, 18, warna));
        teks.setIconTextGap(10);
        teks.setText(pesan);
        teks.setForeground(warna.darker());
        repaint();
        if (tetap) pudar.stop();
        else pudar.restart();
    }

    public void sembunyi() {
        warna = null;
        teks.setIcon(null);
        teks.setText(" ");
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (warna != null) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            g2.setColor(Tema.muda(warna, 0.08));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.setColor(Tema.muda(warna, 0.35));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.dispose();
        }
        super.paintComponent(g);
    }
}
