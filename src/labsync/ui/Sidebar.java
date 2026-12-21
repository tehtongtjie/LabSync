package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

// menu navigasi di sisi kiri jendela
// bagian atas berisi logo, bagian tengah berisi daftar menu, dan bagian bawah (kaki) bisa diisi komponen lain
public class Sidebar extends JPanel {

    // tempat daftar menu yang disusun dari atas ke bawah
    private final JPanel daftar = new JPanel();
    private final JPanel kaki = new JPanel(new BorderLayout());
    // menyimpan semua menu berdasarkan id, LinkedHashMap dipakai supaya urutannya
    // sesuai urutan ditambahkan
    private final Map<String, Item> item = new LinkedHashMap<>();
    // aksi yang dijalankan saat menu diklik, menerima id menu tersebut
    private final Consumer<String> saatDipilih;

    public Sidebar(String subjudul, Consumer<String> saatDipilih) {
        super(new BorderLayout());
        this.saatDipilih = saatDipilih;
        setBackground(Tema.PERMUKAAN);
        // lebar sidebar tetap 250 px, tingginya mengikuti jendela
        setPreferredSize(new Dimension(250, 0));
        // garis tipis di sisi kanan sebagai pemisah dengan konten
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Tema.GARIS));

        // bagian logo, berisi gambar logo di kiri lalu nama aplikasi dan subjudul di
        // kanannya
        JPanel logo = new JPanel(new BorderLayout(10, 0));
        logo.setOpaque(false);
        logo.setBorder(BorderFactory.createEmptyBorder(22, 20, 22, 20));
        logo.add(new Logo(36), BorderLayout.WEST);
        JPanel teks = new JPanel(new BorderLayout());
        teks.setOpaque(false);
        teks.add(Tema.label("LabSync", Font.BOLD, 17, Tema.TEKS), BorderLayout.NORTH);
        teks.add(Tema.label(subjudul, Font.PLAIN, 12, Tema.PUDAR), BorderLayout.SOUTH);
        logo.add(teks, BorderLayout.CENTER);

        // daftar menu memakai BoxLayout vertikal
        daftar.setOpaque(false);
        daftar.setLayout(new BoxLayout(daftar, BoxLayout.Y_AXIS));
        daftar.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));

        // bagian kaki diberi garis pemisah di atasnya
        kaki.setOpaque(false);
        kaki.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.GARIS),
                BorderFactory.createEmptyBorder(14, 18, 16, 18)));

        add(logo, BorderLayout.NORTH);
        add(daftar, BorderLayout.CENTER);
        add(kaki, BorderLayout.SOUTH);
    }

    // menambahkan judul kelompok menu, ditulis huruf kapital kecil berwarna abu
    public void judulBagian(String teks) {
        JLabel l = Tema.label(teks.toUpperCase(), Font.BOLD, 11, Tema.PUDAR);
        l.setBorder(BorderFactory.createEmptyBorder(14, 10, 6, 10));
        l.setAlignmentX(LEFT_ALIGNMENT);
        daftar.add(l);
    }

    // menambahkan satu menu baru, menu pertama yang ditambahkan otomatis menjadi
    // menu aktif
    public void tambah(String id, String teks, Ikon.Jenis ikon) {
        Item i = new Item(id, teks, ikon);
        item.put(id, i);
        daftar.add(i);
        // jarak 2 px antarmenu
        daftar.add(Box.createVerticalStrut(2));
        if (item.size() == 1)
            i.terpilih = true;
    }

    // menandai menu dengan id tertentu sebagai aktif, menu lainnya otomatis tidak
    // aktif
    public void pilih(String id) {
        for (Item i : item.values()) {
            i.terpilih = i.id.equals(id);
            i.repaint();
        }
    }

    // mengubah angka di sisi kanan menu, misalnya jumlah permintaan yang menunggu
    // persetujuan
    // hanya digambar ulang kalau angkanya memang berubah supaya tidak repaint terus
    // setiap siaran masuk
    public void angka(String id, int n) {
        Item i = item.get(id);
        if (i != null && i.angka != n) {
            i.angka = n;
            i.repaint();
        }
    }

    // memberikan panel kaki supaya aplikasi bisa mengisinya sendiri
    public JPanel kaki() {
        return kaki;
    }

    // satu baris menu yang berisi ikon, teks, dan angka (kalau ada)
    private class Item extends JComponent {
        final String id;
        final String teks;
        final Ikon.Jenis ikon;
        boolean terpilih = false;
        // bernilai true selama kursor mouse berada di atas menu
        boolean diatas = false;
        // angka 0 berarti lencana angka tidak ditampilkan
        int angka = 0;

        Item(String id, String teks, Ikon.Jenis ikon) {
            this.id = id;
            this.teks = teks;
            this.ikon = ikon;
            setAlignmentX(LEFT_ALIGNMENT);
            // tinggi menu dikunci 40 px, lebarnya boleh mengikuti sidebar
            setPreferredSize(new Dimension(220, 40));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                // saat diklik, menu ini menjadi aktif lalu aplikasi diberi tahu id menunya
                @Override
                public void mouseClicked(MouseEvent e) {
                    pilih(Item.this.id);
                    saatDipilih.accept(Item.this.id);
                }

                // dua method berikut untuk efek hover saat mouse masuk dan keluar
                @Override
                public void mouseEntered(MouseEvent e) {
                    diatas = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    diatas = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            int w = getWidth(), h = getHeight();

            // latar menu: warna utama yang muda kalau aktif, abu kalau di-hover, kosong
            // kalau biasa
            if (terpilih) {
                g2.setColor(Tema.muda(Tema.UTAMA, 0.09));
                g2.fillRoundRect(0, 0, w, h, 10, 10);
            } else if (diatas) {
                g2.setColor(Tema.HOVER);
                g2.fillRoundRect(0, 0, w, h, 10, 10);
            }

            // ikon 18 px di kiri, posisinya di tengah secara tegak
            Color warna = terpilih ? Tema.UTAMA : Tema.TEKS_2;
            new Ikon(ikon, 18, warna).paintIcon(this, g2, 12, (h - 18) / 2);

            // teks menu dimulai dari x = 40, tepat setelah ikon, dan dibuat tebal kalau
            // menu aktif
            g2.setFont(Tema.huruf(terpilih ? Font.BOLD : Font.PLAIN, 14));
            g2.setColor(terpilih ? Tema.UTAMA : Tema.TEKS);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(teks, 40, (h - fm.getHeight()) / 2 + fm.getAscent());

            // lencana angka di sisi kanan, hanya muncul kalau angkanya lebih dari 0
            if (angka > 0) {
                String a = String.valueOf(angka);
                g2.setFont(Tema.huruf(Font.BOLD, 11));
                fm = g2.getFontMetrics();
                // lebar minimal 22 px supaya angka satu digit tetap berbentuk bulat
                int bw = Math.max(22, fm.stringWidth(a) + 12), bh = 20;
                // warna utama kalau menu aktif, merah muda kalau tidak aktif supaya menarik
                // perhatian
                g2.setColor(terpilih ? Tema.UTAMA : Tema.muda(Tema.BAHAYA, 0.14));
                g2.fillRoundRect(w - bw - 10, (h - bh) / 2, bw, bh, bh, bh);
                g2.setColor(terpilih ? Color.WHITE : Tema.BAHAYA);
                g2.drawString(a, w - bw - 10 + (bw - fm.stringWidth(a)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
            }
            g2.dispose();
        }
    }
}