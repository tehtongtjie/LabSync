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

// kotak pesan berwarna untuk memberi tahu hasil aksi, misalnya pinjam berhasil atau ditolak
// pesan hilang sendiri setelah 7 detik, kecuali diminta untuk tetap tampil
public class Notifikasi extends JPanel {

    private final JLabel teks = Tema.label(" ", Font.BOLD, 14, Tema.TEKS);
    // warna notifikasi saat ini, null berarti notifikasi sedang disembunyikan
    private Color warna = null;
    // timer untuk menyembunyikan pesan secara otomatis
    private final Timer pudar;

    public Notifikasi() {
        super(new BorderLayout());
        // latar bawaan dimatikan karena kotaknya digambar sendiri di paintComponent
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 16));
        add(teks, BorderLayout.CENTER);
        // setelah 7 detik pesan disembunyikan, timer cukup berjalan sekali
        pudar = new Timer(7000, e -> sembunyi());
        pudar.setRepeats(false);
        // saat pertama dibuat, notifikasi belum menampilkan apa pun
        sembunyi();
    }

    // menampilkan pesan yang nantinya hilang sendiri
    public void tampil(String pesan, Color warna) {
        tampil(pesan, warna, false);
    }

    // menampilkan pesan, kalau tetap bernilai true pesan tidak akan hilang sendiri
    public void tampil(String pesan, Color warna, boolean tetap) {
        this.warna = warna;
        // ikon dipilih sesuai warna pesan, misalnya hijau memakai tanda centang dan
        // merah memakai tanda larang
        // perbandingan memakai == karena yang dikirim selalu konstanta warna dari kelas
        // Tema
        Ikon.Jenis jenis = warna == Tema.SUKSES ? Ikon.Jenis.SETUJU
                : warna == Tema.BAHAYA ? Ikon.Jenis.LARANG
                        : warna == Tema.PERINGATAN ? Ikon.Jenis.PERINGATAN : Ikon.Jenis.PETIR;
        teks.setIcon(new Ikon(jenis, 18, warna));
        teks.setIconTextGap(10);
        teks.setText(pesan);
        // teks memakai versi lebih gelap dari warnanya supaya mudah dibaca di atas
        // latar muda
        teks.setForeground(warna.darker());
        repaint();
        // restart dipakai supaya hitungan 7 detik dimulai lagi dari awal setiap ada
        // pesan baru
        if (tetap)
            pudar.stop();
        else
            pudar.restart();
    }

    // menyembunyikan pesan
    // teks diisi satu spasi, bukan dikosongkan, supaya tinggi panel tidak berubah
    // dan tata letak tidak bergeser
    public void sembunyi() {
        warna = null;
        teks.setIcon(null);
        teks.setText(" ");
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        // kotak hanya digambar kalau sedang ada pesan
        if (warna != null) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            // latar memakai warna pesan yang dibuat sangat muda
            g2.setColor(Tema.muda(warna, 0.08));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            // garis tepi sedikit lebih pekat daripada latarnya
            g2.setColor(Tema.muda(warna, 0.35));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.dispose();
        }
        super.paintComponent(g);
    }
}