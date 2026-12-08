package labsync.demo;

import labsync.jaringan.KlienTCP;
import labsync.jaringan.Protokol;
import labsync.ui.Ikon;
import labsync.ui.Kartu;
import labsync.ui.KartuAngka;
import labsync.ui.Logo;
import labsync.ui.Tema;
import labsync.ui.Tombol;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Versi VISUAL dari Uji Rebutan (demo MODUL 4), dijalankan di laptop petugas.
 *
 * Banyak mahasiswa palsu menekan "Pinjam" untuk barang yang sama di detik yang
 * PERSIS sama.
 * Setiap kotak = satu mahasiswa (satu thread):
 * abu-abu = siap, kuning = mengirim, hijau = BERHASIL, merah = HABIS
 *
 * - Server normal -> kotak hijau tidak pernah lebih banyak dari stok.
 * - Server tidak-aman -> banyak kotak hijau untuk 1 unit barang, stok jadi
 * minus.
 *
 * Argumen opsional: [IP server]
 */
public class ArenaRebutan extends JFrame {

    private final KlienTCP klien;
    private final String host;
    private final JComboBox<String> pilihBarang = new JComboBox<>();
    private final List<String> idBarang = new ArrayList<>();
    private final JSpinner jumlah = new JSpinner(new SpinnerNumberModel(30, 2, 60, 1));
    private final JPanel arena = new JPanel(new GridLayout(0, 10, 10, 10));
    private final List<Kotak> kotak = new ArrayList<>();
    private final KartuAngka angkaSebelum = new KartuAngka("Stok sebelum", "unit tersedia di server", Ikon.Jenis.KOTAK,
            Tema.INFO);
    private final KartuAngka angkaBerhasil = new KartuAngka("Berhasil meminjam", "mahasiswa dapat barang",
            Ikon.Jenis.PENGGUNA, Tema.SUKSES);
    private final KartuAngka angkaSesudah = new KartuAngka("Stok sesudah", "tidak boleh minus", Ikon.Jenis.KOTAK,
            Tema.UTAMA);
    private final JLabel teksHasil = Tema.label("Pilih barang, lalu klik Mulai Rebutan.", Font.BOLD, 15, Tema.TEKS_2);
    private final Kartu panelHasil = new Kartu(new BorderLayout(), 16);
    private final Tombol tombolMulai = new Tombol("Mulai Rebutan", Tombol.Gaya.PRIMER, Ikon.Jenis.PETIR);
    private final Tombol tombolBersih = new Tombol("Bersihkan Data Uji", Tombol.Gaya.SEKUNDER, Ikon.Jenis.MUAT_ULANG);
    private final List<String[]> berhasil = Collections.synchronizedList(new ArrayList<>());

    public ArenaRebutan(String host) {
        super("LabSync · Arena Rebutan (Demo Sinkronisasi)");
        this.host = host;
        this.klien = new KlienTCP(host);
        getContentPane().setBackground(Tema.LATAR);

        // ----- bilah atas -----
        JPanel kiriAtas = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        kiriAtas.setOpaque(false);
        kiriAtas.add(new Logo(34));
        JPanel judul = new JPanel(new BorderLayout(0, 2));
        judul.setOpaque(false);
        judul.add(Tema.label("Arena Rebutan", Font.BOLD, 18, Tema.TEKS), BorderLayout.NORTH);
        judul.add(Tema.label("Banyak mahasiswa menekan Pinjam di detik yang sama. Siapa yang dapat barangnya?",
                Font.PLAIN, 13, Tema.TEKS_2), BorderLayout.SOUTH);
        kiriAtas.add(judul);
        JPanel atas = new JPanel(new BorderLayout());
        atas.setBackground(Tema.PERMUKAAN);
        atas.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.GARIS),
                BorderFactory.createEmptyBorder(14, 22, 14, 26)));
        atas.add(kiriAtas, BorderLayout.WEST);

        // ----- pengaturan -----
        pilihBarang.setFont(Tema.huruf(Font.PLAIN, 14));
        pilihBarang.setPreferredSize(new Dimension(300, 38));
        pilihBarang.setBackground(Tema.PERMUKAAN);
        jumlah.setFont(Tema.huruf(Font.PLAIN, 14));
        jumlah.setPreferredSize(new Dimension(80, 38));
        tombolMulai.addActionListener(e -> mulai());
        tombolBersih.addActionListener(e -> bersihkan());
        tombolBersih.setEnabled(false);
        Tombol muat = new Tombol("Muat Ulang", Tombol.Gaya.HANTU, Ikon.Jenis.MUAT_ULANG);
        muat.addActionListener(e -> muatBarang());

        JPanel atur = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        atur.setOpaque(false);
        atur.add(Tema.label("Barang", Font.BOLD, 13, Tema.TEKS_2));
        atur.add(pilihBarang);
        atur.add(Box.jarak(8));
        atur.add(Tema.label("Jumlah mahasiswa", Font.BOLD, 13, Tema.TEKS_2));
        atur.add(jumlah);
        atur.add(muat);
        JPanel aturKanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        aturKanan.setOpaque(false);
        aturKanan.add(tombolBersih);
        aturKanan.add(tombolMulai);
        Kartu kartuAtur = new Kartu(new BorderLayout(), 16);
        kartuAtur.add(atur, BorderLayout.WEST);
        kartuAtur.add(aturKanan, BorderLayout.EAST);

        // ----- tiga angka -----
        JPanel angka = new JPanel(new GridLayout(1, 3, 16, 0));
        angka.setOpaque(false);
        angka.add(angkaSebelum);
        angka.add(angkaBerhasil);
        angka.add(angkaSesudah);
        for (KartuAngka k : new KartuAngka[] { angkaSebelum, angkaBerhasil, angkaSesudah })
            k.atur("-");

        // ----- arena -----
        arena.setOpaque(false);
        JPanel legenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 0));
        legenda.setOpaque(false);
        legenda.add(Tema.label("Satu kotak = satu mahasiswa (satu thread)", Font.BOLD, 14, Tema.TEKS));
        legenda.add(titik(Tema.GARIS_TEBAL, "Siap"));
        legenda.add(titik(Tema.PERINGATAN, "Mengirim"));
        legenda.add(titik(Tema.SUKSES, "Berhasil"));
        legenda.add(titik(Tema.BAHAYA, "Habis"));
        Kartu kartuArena = new Kartu(new BorderLayout(0, 16), 20);
        kartuArena.add(legenda, BorderLayout.NORTH);
        kartuArena.add(arena, BorderLayout.CENTER);

        teksHasil.setIcon(new Ikon(Ikon.Jenis.PETIR, 20, Tema.UTAMA));
        teksHasil.setIconTextGap(12);
        panelHasil.add(teksHasil);

        JPanel tengah = new JPanel(new BorderLayout(0, 16));
        tengah.setOpaque(false);
        tengah.add(angka, BorderLayout.NORTH);
        tengah.add(kartuArena, BorderLayout.CENTER);
        tengah.add(panelHasil, BorderLayout.SOUTH);

        JPanel isi = new JPanel(new BorderLayout(0, 16));
        isi.setOpaque(false);
        isi.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        isi.add(kartuAtur, BorderLayout.NORTH);
        isi.add(tengah, BorderLayout.CENTER);

        setLayout(new BorderLayout());
        add(atas, BorderLayout.NORTH);
        add(isi, BorderLayout.CENTER);
        setSize(1220, 800);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        buatKotak((Integer) jumlah.getValue());
    }

    private static JLabel titik(Color warna, String teks) {
        JLabel l = Tema.label(teks, Font.PLAIN, 13, Tema.TEKS_2);
        l.setIcon(new javax.swing.Icon() {
            public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                Tema.halus(g2);
                g2.setColor(warna);
                g2.fillRoundRect(x, y + 1, 12, 12, 4, 4);
                g2.dispose();
            }

            public int getIconWidth() {
                return 12;
            }

            public int getIconHeight() {
                return 14;
            }
        });
        l.setIconTextGap(7);
        return l;
    }

    /**
     * Kalimat hasil di bawah layar. Tetap tampil (tidak hilang sendiri) supaya bisa
     * dijelaskan.
     */
    private void tampilHasil(String teks, Color warna, Ikon.Jenis ikon) {
        teksHasil.setText(teks);
        teksHasil.setForeground(warna.darker());
        teksHasil.setIcon(new Ikon(ikon, 20, warna));
        panelHasil.tandai(warna);
    }

    /** Satu kotak = satu mahasiswa palsu. */
    private static class Kotak extends JComponent {
        final String nim;
        Color warna = null; // null = siap
        String teks = "Siap";

        Kotak(String nim) {
            this.nim = nim;
            setPreferredSize(new Dimension(90, 58));
        }

        void atur(Color warna, String teks) {
            this.warna = warna;
            this.teks = teks;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Tema.halus(g2);
            int w = getWidth() - 1, h = getHeight() - 1;
            if (warna == null) {
                g2.setColor(Tema.HOVER);
                g2.fillRoundRect(0, 0, w, h, 12, 12);
                g2.setColor(Tema.GARIS);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, w, h, 12, 12);
            } else {
                g2.setColor(warna);
                g2.fillRoundRect(0, 0, w, h, 12, 12);
            }
            g2.setColor(warna == null ? Tema.TEKS_2 : Color.WHITE);
            g2.setFont(Tema.huruf(Font.BOLD, 13));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(nim, (getWidth() - fm.stringWidth(nim)) / 2, getHeight() / 2 - 2);
            g2.setColor(warna == null ? Tema.PUDAR : new Color(255, 255, 255, 220));
            g2.setFont(Tema.huruf(Font.PLAIN, 11));
            fm = g2.getFontMetrics();
            g2.drawString(teks, (getWidth() - fm.stringWidth(teks)) / 2, getHeight() / 2 + 14);
            g2.dispose();
        }
    }

    private void buatKotak(int n) {
        arena.removeAll();
        kotak.clear();
        for (int i = 1; i <= n; i++) {
            Kotak k = new Kotak(String.format("UJI%03d", i));
            kotak.add(k);
            arena.add(k);
        }
        arena.revalidate();
        arena.repaint();
    }

    // =====================================================================
    // AKSI
    // =====================================================================
    void muatBarang() {
        new Thread(() -> {
            String daftar = klien.kirim("DAFTAR");
            SwingUtilities.invokeLater(() -> {
                String terpilih = pilihBarang.getSelectedIndex() >= 0 ? idBarang.get(pilihBarang.getSelectedIndex())
                        : "L1-LCD";
                pilihBarang.removeAllItems();
                idBarang.clear();
                String[] p = Protokol.pecah(daftar);
                if (!p[0].equals("BARANG")) {
                    tampilHasil(p.length > 1 ? p[1] : daftar, Tema.BAHAYA, Ikon.Jenis.PERINGATAN);
                    return;
                }
                for (int i = 1; i < p.length; i++) {
                    String[] k = p[i].split(",");
                    if (!k[6].equals("PINJAM"))
                        continue;
                    idBarang.add(k[0]);
                    pilihBarang
                            .addItem(k[3] + " · " + Protokol.namaLab(k[1]).substring(0, 5) + "  (stok " + k[5] + ")");
                    if (k[0].equals(terpilih))
                        pilihBarang.setSelectedIndex(idBarang.size() - 1);
                }
            });
        }).start();
    }

    private void mulai() {
        if (pilihBarang.getSelectedIndex() < 0) {
            tampilHasil("Daftar barang belum termuat. Pastikan server menyala.", Tema.BAHAYA, Ikon.Jenis.PERINGATAN);
            return;
        }
        String barangId = idBarang.get(pilihBarang.getSelectedIndex());
        String lab = barangId.substring(0, 2);
        int n = (Integer) jumlah.getValue();
        buatKotak(n);
        berhasil.clear();
        angkaBerhasil.atur("0", Tema.TEKS);
        angkaSesudah.atur("-", Tema.TEKS);
        tombolMulai.setEnabled(false);
        tombolBersih.setEnabled(false);
        tampilHasil("Menyiapkan " + n + " mahasiswa...", Tema.UTAMA, Ikon.Jenis.JAM);

        new Thread(() -> {
            int stokAwal = stok(klien.kirim("DAFTAR"), barangId);
            SwingUtilities.invokeLater(() -> angkaSebelum.atur(String.valueOf(stokAwal)));
            if (stokAwal <= 0) {
                SwingUtilities.invokeLater(() -> {
                    tampilHasil("Stok barang ini 0. Pilih barang lain atau klik Bersihkan Data Uji.", Tema.PERINGATAN,
                            Ikon.Jenis.PERINGATAN);
                    tombolMulai.setEnabled(true);
                    tombolBersih.setEnabled(true);
                });
                return;
            }

            // MODUL 3: satu thread per mahasiswa, semuanya menunggu aba-aba yang sama
            CountDownLatch aba = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(n);
            for (Kotak k : kotak) {
                pool.submit(() -> {
                    KlienTCP kl = new KlienTCP(host);
                    kl.kirim("STATUS"); // buka koneksi dulu
                    SwingUtilities.invokeLater(() -> k.atur(Tema.PERINGATAN, "Mengirim..."));
                    try {
                        aba.await();
                    } catch (InterruptedException e) {
                        return;
                    }
                    String[] p = Protokol
                            .pecah(kl.kirim(Protokol.gabung("PINJAM", k.nim, "Mahasiswa " + k.nim, lab, barangId)));
                    kl.tutup();
                    if (p[0].equals("OK"))
                        berhasil.add(new String[] { p[1], k.nim });
                    SwingUtilities.invokeLater(() -> {
                        if (p[0].equals("OK"))
                            k.atur(Tema.SUKSES, "BERHASIL");
                        else if (p[0].equals("HABIS"))
                            k.atur(Tema.BAHAYA, "HABIS");
                        else
                            k.atur(Tema.PUDAR, "Ditolak");
                        angkaBerhasil.atur(String.valueOf(berhasil.size()));
                    });
                });
            }
            try {
                Thread.sleep(1200); // beri waktu semua thread siap
                aba.countDown(); // "3, 2, 1, PINJAM!"
                pool.shutdown();
                pool.awaitTermination(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                return;
            }

            int stokAkhir = stok(klien.kirim("DAFTAR"), barangId);
            int jumlahBerhasil = berhasil.size();
            SwingUtilities.invokeLater(() -> {
                angkaSesudah.atur(String.valueOf(stokAkhir), stokAkhir < 0 ? Tema.BAHAYA : Tema.TEKS);
                angkaBerhasil.atur(String.valueOf(jumlahBerhasil),
                        jumlahBerhasil > stokAwal ? Tema.BAHAYA : Tema.SUKSES);
                if (jumlahBerhasil <= stokAwal) {
                    tampilHasil("AMAN: " + jumlahBerhasil + " dari " + n + " mahasiswa berhasil, sesuai stok "
                            + stokAwal + " unit. synchronized bekerja.", Tema.SUKSES, Ikon.Jenis.SETUJU);
                } else {
                    tampilHasil("RACE CONDITION: " + jumlahBerhasil + " mahasiswa berhasil meminjam, padahal stok cuma "
                            + stokAwal + " unit! Stok jadi " + stokAkhir + ".", Tema.BAHAYA, Ikon.Jenis.LARANG);
                }
                tombolMulai.setEnabled(true);
                tombolBersih.setEnabled(jumlahBerhasil > 0);
                muatBarang();
            });
        }, "Arena").start();
    }

    /**
     * Mengembalikan semua pinjaman hasil uji supaya stok normal lagi (butuh IP
     * petugas).
     */
    private void bersihkan() {
        tombolBersih.setEnabled(false);
        new Thread(() -> {
            List<String[]> daftar;
            synchronized (berhasil) {
                daftar = new ArrayList<>(berhasil);
            }
            String terakhir = "OK";
            for (String[] b : daftar) {
                klien.kirim(Protokol.gabung("KEMBALI", b[0], b[1], "BAIK", "data uji"));
                terakhir = klien.kirim(Protokol.gabung("VERIFIKASI", b[0], "BAIK"));
            }
            berhasil.clear();
            String hasilAkhir = terakhir;
            SwingUtilities.invokeLater(() -> {
                boolean ok = hasilAkhir.startsWith("OK");
                tampilHasil(ok ? "Data uji dibersihkan, stok kembali normal." : Protokol.pecah(hasilAkhir)[1],
                        ok ? Tema.SUKSES : Tema.BAHAYA, ok ? Ikon.Jenis.SETUJU : Ikon.Jenis.PERINGATAN);
                for (Kotak k : kotak)
                    k.atur(null, "Siap");
                angkaBerhasil.atur("-", Tema.TEKS);
                angkaSesudah.atur("-", Tema.TEKS);
                angkaSebelum.atur("-");
                muatBarang();
            });
        }, "Arena-Bersih").start();
    }

    private static int stok(String daftar, String barangId) {
        for (String bagian : Protokol.pecah(daftar)) {
            String[] k = bagian.split(",");
            if (k[0].equals(barangId) && k.length >= 6)
                return Integer.parseInt(k[5]);
        }
        return 0;
    }

    /** Jarak kosong kecil di dalam FlowLayout. */
    private static final class Box {
        static JComponent jarak(int lebar) {
            JPanel p = new JPanel();
            p.setOpaque(false);
            p.setPreferredSize(new Dimension(lebar, 1));
            return p;
        }
    }

    public static void main(String[] args) {
        Tema.pasang();
        String host = args.length > 0 ? args[0] : "localhost";
        SwingUtilities.invokeLater(() -> {
            ArenaRebutan app = new ArenaRebutan(host);
            app.setLocationRelativeTo(null);
            app.setVisible(true);
            app.muatBarang();
        });
    }
}