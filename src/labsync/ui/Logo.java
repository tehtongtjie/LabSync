package labsync.ui;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;

// logo LabSync berupa kotak bergradasi indigo ke ungu dengan dua busur putih yang saling berhadapan
// bentuk dua busur melingkar ini dipakai sebagai simbol sinkronisasi
public class Logo extends JComponent {

    private final int ukuran;

    public Logo(int ukuran) {
        this.ukuran = ukuran;
        // ukuran dikunci persegi supaya logonya tidak gepeng
        setPreferredSize(new Dimension(ukuran, ukuran));
        setMinimumSize(new Dimension(ukuran, ukuran));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int s = ukuran;
        // logo diletakkan di tengah secara tegak kalau komponennya lebih tinggi dari
        // logo
        int y = (getHeight() - s) / 2;

        // latar kotak dengan gradasi miring dari pojok kiri atas (indigo) ke pojok
        // kanan bawah (ungu)
        g2.setPaint(new GradientPaint(0, y, new Color(99, 102, 241), s, y + s, new Color(124, 58, 237)));
        g2.fillRoundRect(0, y, s, s, s / 3, s / 3);

        // ketebalan garis ikut ukuran logo supaya tetap proporsional saat diperbesar
        // atau diperkecil
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(s / 12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        // m adalah jarak busur dari tepi kotak, d adalah diameter lingkaran busurnya
        int m = s / 4, d = s - 2 * m;
        // busur atas dari sudut 30 sampai 170 derajat, busur bawah dari 210 sampai 350
        // derajat
        g2.drawArc(m, y + m, d, d, 30, 140);
        g2.drawArc(m, y + m, d, d, 210, 140);

        // dua garis pendek di ujung kanan atas dan kiri bawah sebagai penanda arah
        // putaran
        int r = s / 9;
        g2.drawLine(m + d - r / 2, y + m + d / 4 - r, m + d - r / 2, y + m + d / 4 + r / 2);
        g2.drawLine(m + r / 2, y + m + 3 * d / 4 + r, m + r / 2, y + m + 3 * d / 4 - r / 2);
        g2.dispose();
    }
}