package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JTextField;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

// kolom isian bersudut bulat yang punya teks petunjuk saat masih kosong
// bingkainya berubah jadi warna utama ketika kolom sedang diklik
public class Isian extends JTextField {

    // teks abu yang muncul selama kolom kosong, misalnya "Masukkan NIM"
    private final String petunjuk;

    public Isian(String petunjuk) {
        this.petunjuk = petunjuk;
        // latar bawaan dimatikan karena kotaknya digambar sendiri di paintComponent
        setOpaque(false);
        setFont(Tema.huruf(Font.PLAIN, 15));
        setForeground(Tema.TEKS);
        setCaretColor(Tema.UTAMA);
        setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));

        // gambar ulang setiap fokus berubah supaya warna bingkai dan teks petunjuk ikut
        // berganti
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int w = getWidth(), h = getHeight();

        // saat fokus, ada garis tebal transparan di sekeliling kotak sebagai efek
        // cahaya
        if (hasFocus()) {
            g2.setColor(Tema.muda(Tema.UTAMA, 0.18));
            g2.setStroke(new BasicStroke(4f));
            g2.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
        }

        // latar putih kotak isian
        g2.setColor(Tema.PERMUKAAN);
        g2.fillRoundRect(2, 2, w - 5, h - 5, 10, 10);

        // bingkai tipis, berwarna utama kalau fokus dan abu kalau tidak
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(hasFocus() ? Tema.UTAMA : Tema.GARIS_TEBAL);
        g2.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
        g2.dispose();

        // teks dan kursor ketikan digambar oleh JTextField seperti biasa
        super.paintComponent(g);

        // teks petunjuk hanya muncul kalau kolom kosong dan sedang tidak diklik
        if (getText().isEmpty() && !hasFocus()) {
            Graphics2D g3 = (Graphics2D) g.create();
            Tema.halus(g3);
            g3.setColor(Tema.PUDAR);
            g3.setFont(getFont());
            // posisi x mengikuti jarak kiri isian, posisi y dihitung supaya teks berada di
            // tengah secara vertikal
            g3.drawString(petunjuk, getInsets().left,
                    (h - g3.getFontMetrics().getHeight()) / 2 + g3.getFontMetrics().getAscent());
            g3.dispose();
        }
    }

    // gambar ulang setelah teks diubah dari kode, supaya petunjuk hilang atau
    // muncul dengan benar
    @Override
    public void setText(String t) {
        super.setText(t);
        repaint();
    }

    // warna bingkai saat kolom sedang fokus
    public static Color warnaFokus() {
        return Tema.UTAMA;
    }
}