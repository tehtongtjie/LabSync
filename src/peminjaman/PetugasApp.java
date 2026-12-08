package peminjaman;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.io.IOException;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dashboard petugas lab: statistik, semua pinjaman aktif, tombol pengembalian,
 * stok tiap alat, dan aktivitas terbaru yang masuk langsung lewat siaran UDP.
 * Argumen opsional: [alamat IP server]
 */
public class PetugasApp extends JFrame {

    private final KlienTCP klien;
    private final DefaultTableModel modelAktif = new DefaultTableModel(
            new String[]{"ID", "NIM", "Nama", "Alat", "Dipinjam", "Batas", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable tabel = new JTable(modelAktif);
    private final JPanel panelStok = new JPanel();
    private final DefaultListModel<String> modelAktivitas = new DefaultListModel<>();
    private final Map<String, String> namaAlat = new LinkedHashMap<>();
    private final Tema.Notifikasi notifikasi = new Tema.Notifikasi();
    private final JLabel labelSiaran = Tema.label("Menunggu siaran UDP...", Font.PLAIN, 12, Tema.TEKS_PUDAR);

    private final JLabel angkaAktif = Tema.label("0", Font.BOLD, 30, Tema.TEKS);
    private final JLabel angkaTerlambat = Tema.label("0", Font.BOLD, 30, Tema.MERAH);
    private final JLabel angkaTersedia = Tema.label("0", Font.BOLD, 30, Tema.HIJAU);
    private final JLabel angkaTotal = Tema.label("dari 0 unit", Font.PLAIN, 13, Tema.TEKS_PUDAR);

    private volatile long terakhirSiaran = 0;
    private String idEventTerakhir = "";

    public PetugasApp(String host) {
        super("Dashboard Petugas Lab");
        this.klien = new KlienTCP(host);
        getContentPane().setBackground(Tema.LATAR);

        Tema.Kepala kepala = new Tema.Kepala("Dashboard Petugas Lab",
                "Pantau peminjaman alat secara langsung. Server: " + host);

        // ----- Kartu statistik -----
        JPanel statistik = new JPanel(new GridLayout(1, 3, 16, 0));
        statistik.setOpaque(false);
        statistik.add(kartuAngka("Pinjaman aktif", angkaAktif, Tema.label("sedang dipinjam", Font.PLAIN, 13, Tema.TEKS_PUDAR), Tema.UTAMA));
        statistik.add(kartuAngka("Terlambat", angkaTerlambat, Tema.label("lewat batas waktu", Font.PLAIN, 13, Tema.TEKS_PUDAR), Tema.MERAH));
        statistik.add(kartuAngka("Unit tersedia", angkaTersedia, angkaTotal, Tema.HIJAU));

        // ----- Tabel pinjaman aktif -----
        aturTabel();
        Tema.Tombol tombolKembali = new Tema.Tombol("Tandai Dikembalikan", Tema.HIJAU);
        tombolKembali.addActionListener(e -> kembalikan());
        Tema.Tombol tombolMuat = new Tema.Tombol("Muat Ulang", Tema.UTAMA, true);
        tombolMuat.addActionListener(e -> muatUlang());
        JPanel tombol = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        tombol.setOpaque(false);
        tombol.add(tombolMuat);
        tombol.add(tombolKembali);

        Tema.Kartu kartuTabel = new Tema.Kartu(new BorderLayout(0, 12));
        kartuTabel.add(judul("Pinjaman aktif", "Pilih baris lalu klik Tandai Dikembalikan"), BorderLayout.NORTH);
        kartuTabel.add(Tema.gulir(tabel), BorderLayout.CENTER);
        kartuTabel.add(tombol, BorderLayout.SOUTH);

        // ----- Stok dan aktivitas -----
        panelStok.setOpaque(false);
        panelStok.setLayout(new BoxLayout(panelStok, BoxLayout.Y_AXIS));
        Tema.Kartu kartuStok = new Tema.Kartu(new BorderLayout(0, 10));
        kartuStok.add(judul("Stok alat", "Update otomatis lewat siaran UDP"), BorderLayout.NORTH);
        kartuStok.add(Tema.gulir(panelStok), BorderLayout.CENTER);

        JList<String> daftarAktivitas = new JList<>(modelAktivitas);
        daftarAktivitas.setCellRenderer(new PenggambarAktivitas());
        daftarAktivitas.setOpaque(false);
        Tema.Kartu kartuAktivitas = new Tema.Kartu(new BorderLayout(0, 10));
        kartuAktivitas.add(judul("Aktivitas terbaru", null), BorderLayout.NORTH);
        kartuAktivitas.add(Tema.gulir(daftarAktivitas), BorderLayout.CENTER);

        JPanel kanan = new JPanel(new GridLayout(2, 1, 0, 16));   // stok di atas, aktivitas di bawah
        kanan.setOpaque(false);
        kanan.setPreferredSize(new Dimension(360, 0));
        kanan.add(kartuStok);
        kanan.add(kartuAktivitas);

        JPanel badan = new JPanel(new BorderLayout(16, 0));
        badan.setOpaque(false);
        badan.add(kartuTabel, BorderLayout.CENTER);
        badan.add(kanan, BorderLayout.EAST);

        JPanel isi = new JPanel(new BorderLayout(0, 16));
        isi.setOpaque(false);
        isi.setBorder(BorderFactory.createEmptyBorder(18, 22, 4, 22));
        isi.add(statistik, BorderLayout.NORTH);
        isi.add(badan, BorderLayout.CENTER);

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
        setSize(1240, 760);
        setMinimumSize(new Dimension(1000, 620));
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // Status TERLAMBAT bergantung pada jam, jadi data diperbarui tiap 15 detik
        new Timer(15000, e -> muatUlang()).start();
        new Timer(1000, e -> {
            if (terakhirSiaran > 0 && System.currentTimeMillis() - terakhirSiaran > 6000) {
                labelSiaran.setText("●  Siaran UDP tidak terdeteksi (server mati atau beda jaringan)");
                labelSiaran.setForeground(Tema.MERAH);
            }
        }).start();
    }

    private static JPanel judul(String teks, String keterangan) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setOpaque(false);
        p.add(Tema.label(teks, Font.BOLD, 16, Tema.TEKS), BorderLayout.NORTH);
        if (keterangan != null) p.add(Tema.label(keterangan, Font.PLAIN, 12, Tema.TEKS_PUDAR), BorderLayout.SOUTH);
        return p;
    }

    private static Tema.Kartu kartuAngka(String judul, JLabel angka, JLabel bawah, Color aksen) {
        Tema.Kartu k = new Tema.Kartu(new BorderLayout(14, 0));
        JPanel garis = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Tema.halus(g2);
                g2.setColor(aksen);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                g2.dispose();
            }
        };
        garis.setOpaque(false);
        garis.setPreferredSize(new Dimension(5, 0));
        JPanel teks = new JPanel(new BorderLayout(0, 2));
        teks.setOpaque(false);
        teks.add(Tema.label(judul, Font.BOLD, 13, Tema.TEKS_PUDAR), BorderLayout.NORTH);
        teks.add(angka, BorderLayout.CENTER);
        teks.add(bawah, BorderLayout.SOUTH);
        k.add(garis, BorderLayout.WEST);
        k.add(teks, BorderLayout.CENTER);
        return k;
    }

    private void aturTabel() {
        tabel.setRowHeight(40);
        tabel.setShowGrid(false);
        tabel.setIntercellSpacing(new Dimension(0, 0));
        tabel.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabel.setFillsViewportHeight(true);
        tabel.setBackground(Color.WHITE);
        tabel.setDefaultRenderer(Object.class, new PenggambarSel());

        JTableHeader kepalaTabel = tabel.getTableHeader();
        kepalaTabel.setReorderingAllowed(false);
        kepalaTabel.setPreferredSize(new Dimension(0, 36));
        kepalaTabel.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, f, r, c);
                l.setFont(Tema.huruf(Font.BOLD, 12));
                l.setForeground(Tema.TEKS_PUDAR);
                l.setBackground(new Color(248, 250, 252));
                l.setText(String.valueOf(v).toUpperCase());
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.GARIS),
                        BorderFactory.createEmptyBorder(0, 12, 0, 8)));
                return l;
            }
        });

        int[] lebar = {80, 110, 140, 170, 80, 80, 120};
        for (int i = 0; i < lebar.length; i++) tabel.getColumnModel().getColumn(i).setPreferredWidth(lebar[i]);
    }

    /** Sel tabel: baris bergaris tipis, baris terlambat kemerahan, kolom status berupa label bulat. */
    private class PenggambarSel extends DefaultTableCellRenderer {
        private final Tema.Pil pil = new Tema.Pil("", Tema.HIJAU);
        private final JPanel wadahPil = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 9));

        PenggambarSel() {
            wadahPil.add(pil);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean pilih, boolean fokus, int r, int c) {
            boolean telat = "TERLAMBAT".equals(modelAktif.getValueAt(r, 6));
            Color latar = pilih ? new Color(224, 231, 255) : telat ? new Color(254, 242, 242) : Color.WHITE;
            if (c == 6) {
                pil.atur(telat ? "Terlambat" : "Dipinjam", telat ? Tema.MERAH : Tema.BIRU);
                wadahPil.setBackground(latar);
                wadahPil.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.GARIS));
                return wadahPil;
            }
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, r, c);
            l.setBackground(latar);
            l.setForeground(telat && c <= 3 ? new Color(153, 27, 27) : Tema.TEKS);
            l.setFont(Tema.huruf(c == 0 || c == 2 ? Font.BOLD : Font.PLAIN, 14));
            l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.GARIS),
                    BorderFactory.createEmptyBorder(0, 12, 0, 8)));
            return l;
        }
    }

    /** Baris aktivitas dengan titik berwarna: biru = pinjam, hijau = kembali, merah = terlambat. */
    private static class PenggambarAktivitas extends javax.swing.DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object v, int i, boolean s, boolean f) {
            String teks = String.valueOf(v);
            String jam = teks.substring(0, 8);
            String isi = teks.substring(10);
            Color warna = isi.startsWith("TERLAMBAT") ? Tema.MERAH
                    : isi.contains("mengembalikan") ? Tema.HIJAU : Tema.BIRU;
            String hex = String.format("#%02x%02x%02x", warna.getRed(), warna.getGreen(), warna.getBlue());
            JLabel l = (JLabel) super.getListCellRendererComponent(list, "", i, false, false);
            l.setText("<html><div style='width:225px'><span style='color:" + hex + "'>●</span>&nbsp; <b>" + isi
                    + "</b><br><span style='color:#6b7280'>&nbsp;&nbsp;&nbsp;&nbsp;" + jam + "</span></div></html>");
            l.setFont(Tema.huruf(Font.PLAIN, 13));
            l.setForeground(Tema.TEKS);
            l.setOpaque(false);
            l.setBorder(BorderFactory.createEmptyBorder(6, 2, 6, 2));
            return l;
        }
    }

    // =====================================================================
    private void diLatar(Runnable tugas) {
        new Thread(tugas, "Petugas").start();
    }

    void muatUlang() {
        diLatar(() -> {
            String daftar = klien.kirim("DAFTAR");
            String aktif = klien.kirim("AKTIF");
            SwingUtilities.invokeLater(() -> {
                isiDaftarAlat(daftar);
                isiAktif(aktif);
            });
        });
    }

    private void kembalikan() {
        int baris = tabel.getSelectedRow();
        if (baris < 0) {
            notifikasi.tampil("!  Pilih dulu pinjaman di tabel", Tema.KUNING);
            return;
        }
        String id = (String) modelAktif.getValueAt(baris, 0);
        String nama = (String) modelAktif.getValueAt(baris, 2);
        diLatar(() -> {
            String balasan = klien.kirim(Protokol.gabung("KEMBALI", id));
            String aktif = klien.kirim("AKTIF");
            SwingUtilities.invokeLater(() -> {
                String[] p = Protokol.pecah(balasan);
                if (p[0].equals("OK")) {
                    notifikasi.tampil("✓  " + id + " milik " + nama + " sudah dikembalikan (" + p[2] + ")", Tema.HIJAU);
                } else {
                    notifikasi.tampil("!  " + (p.length > 1 ? p[1] : balasan), Tema.MERAH);
                }
                isiAktif(aktif);
            });
        });
    }

    /** Daftar alat (nama, stok, total) dipakai untuk panel stok dan kartu "Unit tersedia". */
    private void isiDaftarAlat(String balasan) {
        String[] p = Protokol.pecah(balasan);
        if (!p[0].equals("ALAT")) {
            notifikasi.tampil("!  " + (p.length > 1 ? p[1] : balasan), Tema.MERAH);
            return;
        }
        StringBuilder stok = new StringBuilder("STOK");
        for (int i = 1; i < p.length; i++) {
            String[] k = p[i].split(",");
            namaAlat.put(k[0], k[1]);
            stok.append('|').append(k[0]).append(',').append(k[2]).append(',').append(k[3]);
        }
        gambarStok(Protokol.pecah(stok.toString()));
    }

    private void gambarStok(String[] p) {
        panelStok.removeAll();
        int ada = 0, total = 0;
        for (int i = 1; i < p.length; i++) {
            String[] k = p[i].split(",");
            int a = Integer.parseInt(k[1]), t = Integer.parseInt(k[2]);
            ada += Math.max(a, 0);
            total += t;

            JPanel baris = new JPanel(new BorderLayout(10, 4));
            baris.setOpaque(false);
            baris.setBorder(BorderFactory.createEmptyBorder(4, 0, 8, 14));
            baris.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            baris.setAlignmentX(LEFT_ALIGNMENT);
            baris.add(Tema.label(namaAlat.getOrDefault(k[0], k[0]), Font.PLAIN, 13, Tema.TEKS), BorderLayout.WEST);
            JLabel angka = Tema.label(a + " / " + t, Font.BOLD, 13, Tema.BatangStok.warnaUntuk(a, t));
            baris.add(angka, BorderLayout.EAST);
            Tema.BatangStok batang = new Tema.BatangStok();
            batang.atur(a, t);
            baris.add(batang, BorderLayout.SOUTH);
            panelStok.add(baris);
        }
        angkaTersedia.setText(String.valueOf(ada));
        angkaTotal.setText("dari " + total + " unit");
        panelStok.revalidate();
        panelStok.repaint();
    }

    private void isiAktif(String balasan) {
        String[] p = Protokol.pecah(balasan);
        if (!p[0].equals("DATA")) {
            notifikasi.tampil("!  " + (p.length > 1 ? p[1] : balasan), Tema.MERAH);
            return;
        }
        String terpilih = tabel.getSelectedRow() >= 0 ? (String) modelAktif.getValueAt(tabel.getSelectedRow(), 0) : null;
        modelAktif.setRowCount(0);
        int telat = 0;
        for (int i = 1; i < p.length; i++) {
            String[] k = p[i].split(",");
            boolean terlambat = k[6].equals("1");
            if (terlambat) telat++;
            modelAktif.addRow(new Object[]{k[0], k[1], k[2], namaAlat.getOrDefault(k[3], k[3]), k[4], k[5],
                    terlambat ? "TERLAMBAT" : "Dipinjam"});
            if (k[0].equals(terpilih)) tabel.setRowSelectionInterval(i - 1, i - 1);
        }
        angkaAktif.setText(String.valueOf(p.length - 1));
        angkaTerlambat.setText(String.valueOf(telat));
    }

    /** Dipanggil dari thread penerima UDP (MODUL 6). */
    private void terimaSiaran(String pesan) {
        SwingUtilities.invokeLater(() -> {
            terakhirSiaran = System.currentTimeMillis();
            labelSiaran.setForeground(Tema.HIJAU);
            labelSiaran.setText("●  Siaran UDP aktif · update " + LocalTime.now().withNano(0));

            String[] p = Protokol.pecah(pesan);
            if (p[0].equals("STOK")) {
                if (!namaAlat.isEmpty()) gambarStok(p);
            } else if (p[0].equals("EVENT") && !p[1].equals(idEventTerakhir)) {
                idEventTerakhir = p[1];
                modelAktivitas.add(0, LocalTime.now().withNano(0) + "  " + p[2]);
                if (modelAktivitas.size() > 40) modelAktivitas.remove(40);
                if (p[2].startsWith("TERLAMBAT")) {
                    Toolkit.getDefaultToolkit().beep();
                    notifikasi.tampil("⚠  " + p[2], Tema.MERAH);
                }
                muatUlang();
            }
        });
    }

    public static void main(String[] args) {
        Tema.pasang();
        String host = args.length > 0 ? args[0]
                : JOptionPane.showInputDialog(null, "Alamat IP server:", "localhost");
        if (host == null || host.isBlank()) return;
        SwingUtilities.invokeLater(() -> {
            PetugasApp app = new PetugasApp(host.trim());
            try {
                Siaran.dengarkan(app::terimaSiaran, "Penerima-UDP");
            } catch (IOException e) {
                app.labelSiaran.setText("Gagal membuka siaran UDP: " + e.getMessage());
            }
            app.setLocationRelativeTo(null);
            app.setVisible(true);
            app.muatUlang();
        });
    }
}
