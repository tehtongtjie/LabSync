package peminjaman;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aplikasi untuk mahasiswa: melihat stok alat secara live dan meminjam.
 * Argumen opsional: [alamat IP server] [NIM] [nama]
 */
public class MahasiswaApp extends JFrame {

    private final KlienTCP klien;
    private final String nim;
    private final String nama;

    private final JPanel gridAlat = new JPanel(new GridLayout(0, 2, 14, 14));
    private final JPanel daftarSaya = new JPanel();
    private final Map<String, KartuAlat> kartu = new LinkedHashMap<>();
    private final List<String[]> pinjamanSaya = new ArrayList<>();
    private final Tema.Notifikasi notifikasi = new Tema.Notifikasi();
    private final JLabel labelSiaran = Tema.label("Menunggu siaran UDP...", Font.PLAIN, 12, Tema.TEKS_PUDAR);
    private final Tema.Pil pilJumlah = new Tema.Pil("0 / " + Protokol.MAKS_PINJAM_PER_MAHASISWA, Tema.UTAMA);
    private volatile long terakhirSiaran = 0;
    private String idEventTerakhir = "";

    public MahasiswaApp(String host, String nim, String nama) {
        super("Peminjaman Alat Lab - " + nama);
        this.klien = new KlienTCP(host);
        this.nim = nim;
        this.nama = nama;
        getContentPane().setBackground(Tema.LATAR);

        // ----- Kepala -----
        Tema.Kepala kepala = new Tema.Kepala("Peminjaman Alat Lab", "Pilih alat yang ingin dipinjam. Stok berubah otomatis.");
        JPanel pengguna = new JPanel(new BorderLayout(0, 2));
        pengguna.setOpaque(false);
        JLabel lNama = Tema.label(nama, Font.BOLD, 15, Color.WHITE);
        lNama.setHorizontalAlignment(JLabel.RIGHT);
        JLabel lNim = Tema.label(nim, Font.PLAIN, 12, new Color(224, 231, 255));
        lNim.setHorizontalAlignment(JLabel.RIGHT);
        pengguna.add(lNama, BorderLayout.NORTH);
        pengguna.add(lNim, BorderLayout.SOUTH);
        kepala.add(pengguna, BorderLayout.EAST);

        // ----- Daftar alat (kartu) -----
        gridAlat.setOpaque(false);
        JPanel bungkusGrid = new JPanel(new BorderLayout());
        bungkusGrid.setOpaque(false);
        bungkusGrid.add(gridAlat, BorderLayout.NORTH);

        JPanel bagianAlat = new JPanel(new BorderLayout(0, 10));
        bagianAlat.setOpaque(false);
        bagianAlat.add(judulBagian("Alat tersedia", null), BorderLayout.NORTH);
        bagianAlat.add(Tema.gulir(bungkusGrid), BorderLayout.CENTER);

        // ----- Pinjaman saya -----
        daftarSaya.setLayout(new BoxLayout(daftarSaya, BoxLayout.Y_AXIS));
        daftarSaya.setOpaque(false);
        JPanel bagianSaya = new JPanel(new BorderLayout(0, 10));
        bagianSaya.setOpaque(false);
        bagianSaya.add(judulBagian("Pinjaman saya", pilJumlah), BorderLayout.NORTH);
        bagianSaya.add(Tema.gulir(daftarSaya), BorderLayout.CENTER);
        bagianSaya.setPreferredSize(new Dimension(0, 190));

        JPanel isi = new JPanel(new BorderLayout(0, 18));
        isi.setOpaque(false);
        isi.setBorder(BorderFactory.createEmptyBorder(18, 22, 6, 22));
        isi.add(bagianAlat, BorderLayout.CENTER);
        isi.add(bagianSaya, BorderLayout.SOUTH);

        // ----- Bawah -----
        JPanel bawah = new JPanel(new BorderLayout());
        bawah.setOpaque(false);
        bawah.setBorder(BorderFactory.createEmptyBorder(0, 18, 10, 22));
        bawah.add(notifikasi, BorderLayout.CENTER);
        labelSiaran.setHorizontalAlignment(JLabel.RIGHT);
        bawah.add(labelSiaran, BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(kepala, BorderLayout.NORTH);
        add(isi, BorderLayout.CENTER);
        add(bawah, BorderLayout.SOUTH);
        setSize(780, 780);
        setMinimumSize(new Dimension(640, 600));
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // Indikator siaran UDP dan hitung mundur waktu kembali
        new Timer(1000, e -> {
            if (terakhirSiaran > 0 && System.currentTimeMillis() - terakhirSiaran > 6000) {
                labelSiaran.setText("●  Siaran UDP tidak terdeteksi (server mati atau beda jaringan)");
                labelSiaran.setForeground(Tema.MERAH);
            }
        }).start();
        new Timer(20000, e -> gambarPinjamanSaya()).start();
    }

    private static JPanel judulBagian(String teks, Component kanan) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(Tema.label(teks, Font.BOLD, 17, Tema.TEKS), BorderLayout.WEST);
        if (kanan != null) {
            JPanel k = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            k.setOpaque(false);
            k.add(kanan);
            p.add(k, BorderLayout.EAST);
        }
        return p;
    }

    // =====================================================================
    /** Satu kartu alat: lencana kode, nama, batang stok, status, dan tombol Pinjam. */
    private class KartuAlat extends Tema.Kartu {
        final String kode;
        final String namaAlat;
        final Tema.BatangStok batang = new Tema.BatangStok();
        final JLabel teksStok = Tema.label("", Font.PLAIN, 13, Tema.TEKS_PUDAR);
        final Tema.Pil status = new Tema.Pil("", Tema.HIJAU);
        final Tema.Tombol tombol = new Tema.Tombol("Pinjam", Tema.UTAMA);
        int tersedia = -999;

        KartuAlat(String kode, String namaAlat, int tersedia, int total) {
            super(new BorderLayout(14, 0));
            this.kode = kode;
            this.namaAlat = namaAlat;

            JPanel tengah = new JPanel();
            tengah.setOpaque(false);
            tengah.setLayout(new BoxLayout(tengah, BoxLayout.Y_AXIS));
            JLabel lNama = Tema.label(namaAlat, Font.BOLD, 15, Tema.TEKS);
            lNama.setAlignmentX(LEFT_ALIGNMENT);
            teksStok.setAlignmentX(LEFT_ALIGNMENT);
            batang.setAlignmentX(LEFT_ALIGNMENT);
            batang.setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));
            tengah.add(lNama);
            tengah.add(Box.createVerticalStrut(4));
            tengah.add(teksStok);
            tengah.add(Box.createVerticalStrut(8));
            tengah.add(batang);

            JPanel kanan = new JPanel(new BorderLayout(0, 8));
            kanan.setOpaque(false);
            kanan.add(status, BorderLayout.NORTH);
            kanan.add(tombol, BorderLayout.SOUTH);

            add(new Tema.Lencana(kode, Tema.warnaKode(kode), 50), BorderLayout.WEST);
            add(tengah, BorderLayout.CENTER);
            add(kanan, BorderLayout.EAST);
            tombol.addActionListener(e -> pinjam(this));
            atur(tersedia, total, false);
        }

        void atur(int ada, int total, boolean animasi) {
            boolean berubah = tersedia != -999 && ada != tersedia;
            boolean berkurang = ada < tersedia;
            tersedia = ada;
            batang.atur(ada, total);
            teksStok.setText("Tersedia " + ada + " dari " + total + " unit");
            if (ada <= 0) status.atur("Habis", Tema.MERAH);
            else if (ada * 3 <= total) status.atur("Tinggal " + ada, Tema.KUNING);
            else status.atur("Tersedia", Tema.HIJAU);
            tombol.setEnabled(ada > 0);
            if (animasi && berubah) kedip(berkurang ? Tema.KUNING : Tema.HIJAU);
        }
    }

    // =====================================================================
    /** MODUL 3: komunikasi jaringan di thread terpisah supaya GUI tidak hang. */
    private void diLatar(Runnable tugas) {
        new Thread(tugas, "Mahasiswa-" + nim).start();
    }

    void muatAwal() {
        diLatar(() -> {
            String daftar = klien.kirim("DAFTAR");
            String saya = klien.kirim(Protokol.gabung("SAYA", nim));
            SwingUtilities.invokeLater(() -> {
                isiDaftarAlat(daftar);
                isiPinjamanSaya(saya);
            });
        });
    }

    private void pinjam(KartuAlat k) {
        k.tombol.setEnabled(false);
        notifikasi.tampil("Memproses peminjaman " + k.namaAlat + "...", Tema.UTAMA);
        diLatar(() -> {
            String balasan = klien.kirim(Protokol.gabung("PINJAM", nim, nama, k.kode));
            String saya = klien.kirim(Protokol.gabung("SAYA", nim));
            SwingUtilities.invokeLater(() -> {
                String[] p = Protokol.pecah(balasan);
                switch (p[0]) {
                    case "OK":
                        notifikasi.tampil("✓  Berhasil meminjam " + k.namaAlat + " (" + p[1] + "). Kembalikan sebelum pukul " + p[3], Tema.HIJAU);
                        break;
                    case "HABIS":
                        notifikasi.tampil("✕  " + k.namaAlat + " habis, keduluan peminjam lain", Tema.MERAH);
                        break;
                    default:
                        notifikasi.tampil("!  " + (p.length > 1 ? p[1] : balasan), Tema.KUNING);
                }
                k.tombol.setEnabled(k.tersedia > 0);
                isiPinjamanSaya(saya);
            });
        });
    }

    private void isiDaftarAlat(String balasan) {
        String[] p = Protokol.pecah(balasan);
        if (!p[0].equals("ALAT")) {
            notifikasi.tampil("!  " + (p.length > 1 ? p[1] : balasan), Tema.MERAH);
            return;
        }
        gridAlat.removeAll();
        kartu.clear();
        for (int i = 1; i < p.length; i++) {
            String[] k = p[i].split(",");
            KartuAlat ka = new KartuAlat(k[0], k[1], Integer.parseInt(k[2]), Integer.parseInt(k[3]));
            kartu.put(k[0], ka);
            gridAlat.add(ka);
        }
        gridAlat.revalidate();
        gridAlat.repaint();
    }

    private void isiPinjamanSaya(String balasan) {
        String[] p = Protokol.pecah(balasan);
        if (!p[0].equals("DATA")) return;
        pinjamanSaya.clear();
        for (int i = 1; i < p.length; i++) pinjamanSaya.add(p[i].split(","));
        gambarPinjamanSaya();
    }

    /** Menggambar ulang daftar pinjaman, lengkap dengan hitung mundur waktu kembali. */
    private void gambarPinjamanSaya() {
        daftarSaya.removeAll();
        pilJumlah.atur(pinjamanSaya.size() + " / " + Protokol.MAKS_PINJAM_PER_MAHASISWA + " alat",
                pinjamanSaya.size() >= Protokol.MAKS_PINJAM_PER_MAHASISWA ? Tema.KUNING : Tema.UTAMA);
        if (pinjamanSaya.isEmpty()) {
            JLabel kosong = Tema.label("Belum ada alat yang kamu pinjam.", Font.PLAIN, 14, Tema.TEKS_PUDAR);
            kosong.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 4));
            daftarSaya.add(kosong);
        }
        for (String[] k : pinjamanSaya) {
            Tema.Kartu baris = new Tema.Kartu(new BorderLayout(12, 0));
            baris.setBorder(BorderFactory.createEmptyBorder(10, 14, 12, 14));
            baris.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
            baris.setAlignmentX(LEFT_ALIGNMENT);

            KartuAlat ka = kartu.get(k[3]);
            JPanel teks = new JPanel(new GridLayout(2, 1));
            teks.setOpaque(false);
            teks.add(Tema.label((ka != null ? ka.namaAlat : k[3]) + "   ·   " + k[0], Font.BOLD, 14, Tema.TEKS));
            teks.add(Tema.label("Dipinjam " + k[4] + "   ·   batas kembali " + k[5], Font.PLAIN, 12, Tema.TEKS_PUDAR));

            baris.add(new Tema.Lencana(k[3], Tema.warnaKode(k[3]), 40), BorderLayout.WEST);
            baris.add(teks, BorderLayout.CENTER);
            JPanel kanan = new JPanel(new GridLayout(1, 1));
            kanan.setOpaque(false);
            kanan.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
            kanan.add(pilWaktu(k[4], k[5], k[6].equals("1")));
            baris.add(kanan, BorderLayout.EAST);

            daftarSaya.add(baris);
            daftarSaya.add(Box.createVerticalStrut(8));
        }
        daftarSaya.revalidate();
        daftarSaya.repaint();
    }

    /** "Sisa 2 jam 15 menit" atau "Terlambat 5 menit", dihitung dari jam batas kembali. */
    private static Tema.Pil pilWaktu(String jamPinjam, String jamBatas, boolean terlambat) {
        LocalDateTime sekarang = LocalDateTime.now();
        LocalDateTime batas = sekarang.toLocalDate().atTime(LocalTime.parse(jamBatas));
        if (LocalTime.parse(jamBatas).isBefore(LocalTime.parse(jamPinjam)) && !terlambat) {
            batas = batas.plusDays(1);   // batas lewat tengah malam
        }
        long menit = Duration.between(sekarang, batas).toMinutes();
        if (terlambat || menit < 0) {
            return new Tema.Pil("Terlambat " + Math.max(1, -menit) + " menit", Tema.MERAH);
        }
        String sisa = menit >= 60 ? "Sisa " + (menit / 60) + " jam " + (menit % 60) + " menit"
                : menit >= 1 ? "Sisa " + menit + " menit" : "Kurang dari 1 menit";
        return new Tema.Pil(sisa, menit <= 15 ? Tema.KUNING : Tema.HIJAU);
    }

    /** Dipanggil dari thread penerima UDP (MODUL 6). */
    private void terimaSiaran(String pesan) {
        SwingUtilities.invokeLater(() -> {
            terakhirSiaran = System.currentTimeMillis();
            labelSiaran.setForeground(Tema.HIJAU);
            labelSiaran.setText("●  Siaran UDP aktif · update " + LocalTime.now().withNano(0));

            String[] p = Protokol.pecah(pesan);
            if (p[0].equals("STOK")) {
                for (int i = 1; i < p.length; i++) {
                    String[] k = p[i].split(",");
                    KartuAlat ka = kartu.get(k[0]);
                    if (ka != null) ka.atur(Integer.parseInt(k[1]), Integer.parseInt(k[2]), true);
                }
            } else if (p[0].equals("EVENT") && !p[1].equals(idEventTerakhir)) {
                // paket yang sama bisa datang lewat beberapa jaringan, buang duplikatnya
                idEventTerakhir = p[1];
                diLatar(() -> {
                    String saya = klien.kirim(Protokol.gabung("SAYA", nim));
                    SwingUtilities.invokeLater(() -> isiPinjamanSaya(saya));
                });
            }
        });
    }

    public static void main(String[] args) {
        Tema.pasang();
        String host = args.length > 0 ? args[0] : null;
        String nim = args.length > 1 ? args[1] : null;
        String nama = args.length > 2 ? args[2] : null;

        if (host == null || nim == null || nama == null) {
            JTextField fHost = new JTextField(host == null ? "localhost" : host);
            JTextField fNim = new JTextField(nim == null ? "" : nim);
            JTextField fNama = new JTextField(nama == null ? "" : nama);
            Object[] isi = {"Alamat IP server", fHost, " ", "NIM", fNim, " ", "Nama", fNama};
            if (JOptionPane.showConfirmDialog(null, isi, "Masuk - Peminjaman Alat Lab",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            host = fHost.getText().trim();
            nim = Protokol.bersihkan(fNim.getText());
            nama = Protokol.bersihkan(fNama.getText());
            if (nim.isEmpty() || nama.isEmpty()) {
                JOptionPane.showMessageDialog(null, "NIM dan nama wajib diisi.");
                return;
            }
        }

        String h = host, n = nim, nm = nama;
        SwingUtilities.invokeLater(() -> {
            MahasiswaApp app = new MahasiswaApp(h, n, nm);
            try {
                Siaran.dengarkan(app::terimaSiaran, "Penerima-UDP");
            } catch (IOException e) {
                app.labelSiaran.setText("Gagal membuka siaran UDP: " + e.getMessage());
            }
            app.setLocationByPlatform(true);
            app.setVisible(true);
            app.muatAwal();
        });
    }
}
