package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;

/** Bilah judul di atas konten: judul halaman, keterangan, dan komponen tambahan di kanan. */
public class BilahAtas extends JPanel {

    private final JLabel judul = Tema.label("", Font.BOLD, 22, Tema.TEKS);
    private final JLabel keterangan = Tema.label("", Font.PLAIN, 13, Tema.TEKS_2);
    private final JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));

    public BilahAtas() {
        super(new BorderLayout(20, 0));
        setBackground(Tema.PERMUKAAN);
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.GARIS),
                BorderFactory.createEmptyBorder(18, 28, 18, 24)));
        JPanel teks = new JPanel(new BorderLayout(0, 3));
        teks.setOpaque(false);
        teks.add(judul, BorderLayout.NORTH);
        teks.add(keterangan, BorderLayout.SOUTH);
        kanan.setOpaque(false);
        add(teks, BorderLayout.CENTER);
        add(kanan, BorderLayout.EAST);
    }

    public void atur(String judul, String keterangan) {
        this.judul.setText(judul);
        this.keterangan.setText(keterangan);
    }

    public void tambahKanan(JComponent c) {
        JPanel bungkus = new JPanel(new BorderLayout());
        bungkus.setOpaque(false);
        bungkus.add(c, BorderLayout.CENTER);
        kanan.add(bungkus);
    }
}
