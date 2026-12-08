package labsync.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;

/** Ikon garis sederhana yang digambar sendiri (tanpa file gambar), gaya ikon aplikasi SaaS. */
public class Ikon implements Icon {

    public enum Jenis { RINGKASAN, SETUJU, KOTAK, CARI, PERINGATAN, LARANG, JAM, KELUAR, MUAT_ULANG, KUNCI, PETIR, PENGGUNA, CEK }

    private final Jenis jenis;
    private final int ukuran;
    private final Color warna;

    public Ikon(Jenis jenis, int ukuran, Color warna) {
        this.jenis = jenis;
        this.ukuran = ukuran;
        this.warna = warna;
    }

    @Override
    public int getIconWidth() { return ukuran; }

    @Override
    public int getIconHeight() { return ukuran; }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        g2.translate(x, y);
        double s = ukuran / 20.0;   // semua ikon digambar di kotak 20x20 lalu diskalakan
        g2.scale(s, s);
        g2.setColor(warna);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (jenis) {
            case RINGKASAN:
                g2.drawRoundRect(2, 2, 7, 7, 2, 2);
                g2.drawRoundRect(11, 2, 7, 7, 2, 2);
                g2.drawRoundRect(2, 11, 7, 7, 2, 2);
                g2.drawRoundRect(11, 11, 7, 7, 2, 2);
                break;
            case SETUJU:
                g2.drawOval(2, 2, 16, 16);
                garis(g2, 6.5, 10, 9, 12.5, 13.5, 7.5);
                break;
            case CEK:
                garis(g2, 4, 10.5, 8, 14.5, 16, 5.5);
                break;
            case KOTAK:
                garis(g2, 10, 2, 17.5, 6, 17.5, 14, 10, 18, 2.5, 14, 2.5, 6, 10, 2);
                garis(g2, 2.5, 6, 10, 10, 17.5, 6);
                garis(g2, 10, 10, 10, 18);
                break;
            case CARI:
                g2.drawOval(3, 3, 11, 11);
                garis(g2, 12.5, 12.5, 17.5, 17.5);
                break;
            case PERINGATAN:
                garis(g2, 10, 2.5, 18.5, 17, 1.5, 17, 10, 2.5);
                garis(g2, 10, 8, 10, 11.5);
                g2.fill(new java.awt.geom.Ellipse2D.Double(9, 13.5, 2, 2));
                break;
            case LARANG:
                g2.drawOval(2, 2, 16, 16);
                garis(g2, 4.5, 4.5, 15.5, 15.5);
                break;
            case JAM:
                g2.drawOval(2, 2, 16, 16);
                garis(g2, 10, 5.5, 10, 10, 13.5, 12);
                break;
            case KELUAR:
                garis(g2, 8, 3, 3, 3, 3, 17, 8, 17);
                garis(g2, 8, 10, 17.5, 10);
                garis(g2, 14, 6.5, 17.5, 10, 14, 13.5);
                break;
            case MUAT_ULANG:
                g2.drawArc(3, 3, 14, 14, 40, 280);
                garis(g2, 16.5, 2.5, 16.5, 6.5, 12.5, 6.5);
                break;
            case KUNCI:
                g2.drawRoundRect(3, 9, 14, 9, 3, 3);
                g2.drawArc(6, 3, 8, 10, 0, 180);
                garis(g2, 6, 8, 6, 9);
                garis(g2, 14, 8, 14, 9);
                break;
            case PETIR:
                garis(g2, 11, 2, 4, 11.5, 10, 11.5, 9, 18, 16, 8.5, 10, 8.5, 11, 2);
                break;
            case PENGGUNA:
                g2.drawOval(6, 2, 8, 8);
                g2.drawArc(2, 11, 16, 14, 0, 180);
                break;
            default:
        }
        g2.dispose();
    }

    private static void garis(Graphics2D g2, double... titik) {
        Path2D p = new Path2D.Double();
        p.moveTo(titik[0], titik[1]);
        for (int i = 2; i < titik.length; i += 2) p.lineTo(titik[i], titik[i + 1]);
        g2.draw(p);
    }
}
