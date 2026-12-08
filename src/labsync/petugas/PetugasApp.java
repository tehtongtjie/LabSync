package labsync.petugas;

import labsync.jaringan.KlienTCP;
import labsync.jaringan.Protokol;
import labsync.jaringan.Siaran;
import labsync.ui.BilahAtas;
import labsync.ui.Ikon;
import labsync.ui.Isian;
import labsync.ui.Kartu;
import labsync.ui.KartuAngka;
import labsync.ui.KotakDialog;
import labsync.ui.Lencana;
import labsync.ui.Notifikasi;
import labsync.ui.Sidebar;
import labsync.ui.Tabel;
import labsync.ui.Tema;
import labsync.ui.Tombol;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.io.IOException;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Dashboard PETUGAS di komputer ruang prodi (beda gedung dengan lab).
 * Tidak ada login: server hanya menerima perintah petugas dari IP yang
 * terdaftar di petugas_ip.txt.
 * Argumen opsional: [IP server]
 */
public class PetugasApp extends JFrame {

    private final KlienTCP klien;
    private final String host;

    // ----- kerangka -----
    private final Sidebar sidebar;
    private final BilahAtas bilahAtas = new BilahAtas();
    private final CardLayout halaman = new CardLayout();
    private final JPanel isiHalaman = new JPanel(halaman);
    private final Notifikasi notifikasi = new Notifikasi();
    private final Lencana lencanaLab = new Lencana("Memuat...");
    private final Tombol tombolTutup = new Tombol("Proses Penutupan", Tombol.Gaya.BAHAYA, Ikon.Jenis.KUNCI);
    private final Tombol tombolBuka = new Tombol("Buka Lab Lagi", Tombol.Gaya.SUKSES, Ikon.Jenis.SETUJU);
    private final Lencana lencanaServer = new Lencana("Menghubungkan...");
    private final Lencana lencanaUdp = new Lencana("Siaran UDP: menunggu");
    private final JLabel peringatanIp = Tema.label(" ", Font.PLAIN, 12, Tema.BAHAYA);

    // ----- ringkasan -----
    private final KartuAngka kMinta = new KartuAngka("Menunggu persetujuan", "pinjam lintas lab", Ikon.Jenis.SETUJU,
            Tema.PERINGATAN);
    private final KartuAngka kPinjam = new KartuAngka("Sedang dipinjam", "di tangan mahasiswa", Ikon.Jenis.KOTAK,
            Tema.INFO);
    private final KartuAngka kCek = new KartuAngka("Perlu dicek", "cek lewat CCTV", Ikon.Jenis.CARI, Tema.UTAMA);
    private final KartuAngka kTelat = new KartuAngka("Terlambat", "lewat batas waktu", Ikon.Jenis.JAM, Tema.BAHAYA);
    private final JPanel panelPerLab = new JPanel();
    private final DefaultListModel<String> aktivitas = new DefaultListModel<>();

    // ----- tabel -----
    private final Tabel tMinta = new Tabel(new String[] { "ID", "Mahasiswa", "Barang", "Dari", "Dipakai di", "Jam" },
            Set.of());
    private final Tabel tPinjam = new Tabel(
            new String[] { "ID", "Mahasiswa", "Barang", "Lab", "Dipakai di", "Pinjam", "Batas", "Status" },
            Set.of("Status"));
    private final Tabel tCek = new Tabel(
            new String[] { "ID", "Mahasiswa", "Barang", "Lab", "Status", "Catatan mahasiswa" }, Set.of("Status"));
    private final Tabel tLapor = new Tabel(
            new String[] { "ID", "Barang", "Lab", "Jenis", "Keterangan", "Pelapor", "Waktu", "Status" },
            Set.of("Jenis", "Status"));
    private final Tabel tBlokir = new Tabel(new String[] { "NIM", "Alasan", "Sejak" }, Set.of());

    private final Map<String, String[]> judulHalaman = new LinkedHashMap<>();
    private volatile long terakhirSiaran = 0;
    private String idEventTerakhir = "";

    public PetugasApp(String host) {
        super("LabSync · Dashboard Petugas");
        this.host = host;
        this.klien = new KlienTCP(host);
        getContentPane().setBackground(Tema.LATAR);

        // ----- sidebar -----
        sidebar = new Sidebar("Dashboard Petugas", this::buka);
        sidebar.judulBagian("Menu");
        sidebar.tambah("RINGKASAN", "Ringkasan", Ikon.Jenis.RINGKASAN);
        sidebar.judulBagian("Tugas petugas");
        sidebar.tambah("MINTA", "Persetujuan", Ikon.Jenis.SETUJU);
        sidebar.tambah("PINJAM", "Sedang Dipinjam", Ikon.Jenis.KOTAK);
        sidebar.tambah("CEK", "Perlu Dicek", Ikon.Jenis.CARI);
        sidebar.tambah("LAPOR", "Laporan Kerusakan", Ikon.Jenis.PERINGATAN);
        sidebar.tambah("BLOKIR", "Mahasiswa Diblokir", Ikon.Jenis.LARANG);
        JPanel status = new JPanel();
        status.setOpaque(false);
        status.setLayout(new BoxLayout(status, BoxLayout.Y_AXIS));
        for (Component c : new Component[] { Tema.label("KONEKSI", Font.BOLD, 11, Tema.PUDAR), lencanaServer,
                lencanaUdp, peringatanIp }) {
            JPanel baris = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 3));
            baris.setOpaque(false);
            baris.add(c);
            status.add(baris);
        }
        sidebar.kaki().add(status);

        judulHalaman.put("RINGKASAN",
                new String[] { "Ringkasan", "Kondisi keempat lab saat ini, diperbarui langsung lewat siaran UDP" });
        judulHalaman.put("MINTA",
                new String[] { "Persetujuan Lintas Lab", "Barang dari lab lain baru boleh diambil setelah disetujui" });
        judulHalaman.put("PINJAM", new String[] { "Sedang Dipinjam", "Baris merah artinya sudah lewat batas waktu" });
        judulHalaman.put("CEK",
                new String[] { "Perlu Dicek", "Cek lewat CCTV. Rusak atau hilang = mahasiswa diblokir" });
        judulHalaman.put("LAPOR",
                new String[] { "Laporan Kerusakan", "Unit rusak tidak bisa dipinjam sampai ditandai selesai" });
        judulHalaman.put("BLOKIR",
                new String[] { "Mahasiswa Diblokir", "Cabut blokir setelah urusan di prodi selesai" });

        // ----- bilah atas -----
        Tombol muat = new Tombol("Muat Ulang", Tombol.Gaya.SEKUNDER, Ikon.Jenis.MUAT_ULANG);
        muat.addActionListener(e -> muatUlang());
        tombolTutup.addActionListener(e -> penutupan());
        tombolBuka.addActionListener(e -> bukaLab());
        tombolBuka.setVisible(false); // muncul hanya setelah petugas menutup lab
        bilahAtas.tambahKanan(lencanaLab);
        bilahAtas.tambahKanan(muat);
        bilahAtas.tambahKanan(tombolTutup);
        bilahAtas.tambahKanan(tombolBuka);

        // ----- halaman -----
        isiHalaman.setOpaque(false);
        isiHalaman.add(halamanRingkasan(), "RINGKASAN");
        isiHalaman.add(halamanTabel(tMinta, "Permintaan masuk",
                tombol("Tolak", Tombol.Gaya.SEKUNDER, null, () -> aksi(tMinta, "TOLAK")),
                tombol("Setujui", Tombol.Gaya.SUKSES, Ikon.Jenis.CEK, () -> aksi(tMinta, "SETUJUI"))), "MINTA");
        isiHalaman.add(halamanTabel(tPinjam, "Daftar pinjaman aktif",
                tombol("Tandai Hilang", Tombol.Gaya.SEKUNDER, null, () -> verifikasi(tPinjam, "HILANG")),
                tombol("Sudah Kembali (Baik)", Tombol.Gaya.SUKSES, Ikon.Jenis.CEK, () -> verifikasi(tPinjam, "BAIK"))),
                "PINJAM");
        isiHalaman.add(halamanTabel(tCek, "Menunggu pengecekan",
                tombol("Hilang", Tombol.Gaya.SEKUNDER, null, () -> verifikasi(tCek, "HILANG")),
                tombol("Rusak", Tombol.Gaya.PERINGATAN, null, () -> verifikasi(tCek, "RUSAK")),
                tombol("Kondisi Baik", Tombol.Gaya.SUKSES, Ikon.Jenis.CEK, () -> verifikasi(tCek, "BAIK"))), "CEK");
        isiHalaman.add(halamanTabel(tLapor, "Semua laporan",
                tombol("Sudah Diperbaiki / Diganti", Tombol.Gaya.SUKSES, Ikon.Jenis.CEK,
                        () -> aksi(tLapor, "PERBAIKI"))),
                "LAPOR");
        isiHalaman.add(halamanTabel(tBlokir, "Daftar blokir",
                tombol("Cabut Blokir", Tombol.Gaya.PRIMER, null, () -> aksi(tBlokir, "BEBASKAN"))), "BLOKIR");

        tMinta.lebar(90, 220, 220, 80, 110, 80);
        tPinjam.lebar(90, 200, 190, 60, 90, 70, 70, 130);
        tCek.lebar(90, 200, 190, 60, 150, 320);
        tLapor.lebar(80, 170, 60, 100, 280, 180, 100, 110);
        tBlokir.lebar(130, 560, 170);

        JPanel bungkusIsi = new JPanel(new BorderLayout(0, 14));
        bungkusIsi.setOpaque(false);
        bungkusIsi.setBorder(BorderFactory.createEmptyBorder(22, 28, 20, 28));
        bungkusIsi.add(isiHalaman, BorderLayout.CENTER);
        bungkusIsi.add(notifikasi, BorderLayout.SOUTH);

        JPanel kanan = new JPanel(new BorderLayout());
        kanan.setOpaque(false);
        kanan.add(bilahAtas, BorderLayout.NORTH);
        kanan.add(bungkusIsi, BorderLayout.CENTER);

        setLayout(new BorderLayout());
        add(sidebar, BorderLayout.WEST);
        add(kanan, BorderLayout.CENTER);
        setSize(1380, 820);
        setMinimumSize(new Dimension(1150, 680));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        buka("RINGKASAN");

        new Timer(10000, e -> muatUlang()).start();
        new Timer(1000, e -> {
            if (terakhirSiaran > 0 && System.currentTimeMillis() - terakhirSiaran > 6000) {
                lencanaUdp.atur("Siaran UDP terputus", Tema.BAHAYA);
            }
        }).start();
    }

    private void buka(String id) {
        sidebar.pilih(id);
        String[] j = judulHalaman.get(id);
        bilahAtas.atur(j[0], j[1]);
        halaman.show(isiHalaman, id);
    }

    // =====================================================================
    // HALAMAN
    // =====================================================================
    private JPanel halamanRingkasan() {
        JPanel angka = new JPanel(new GridLayout(1, 4, 16, 0));
        angka.setOpaque(false);
        angka.add(kMinta);
        angka.add(kPinjam);
        angka.add(kCek);
        angka.add(kTelat);

        // kondisi per lab
        panelPerLab.setOpaque(false);
        panelPerLab.setLayout(new BoxLayout(panelPerLab, BoxLayout.Y_AXIS));
        Kartu kartuLab = new Kartu(new BorderLayout(0, 12));
        kartuLab.add(judulKartu("Kondisi per lab", "Jumlah barang di luar, menunggu dicek, dan laporan rusak"),
                BorderLayout.NORTH);
        kartuLab.add(panelPerLab, BorderLayout.CENTER);

        // aktivitas langsung
        JList<String> daftar = new JList<>(aktivitas);
        daftar.setCellRenderer(new PenggambarAktivitas());
        daftar.setOpaque(false);
        Kartu kartuAktivitas = new Kartu(new BorderLayout(0, 12));
        kartuAktivitas.add(judulKartu("Aktivitas langsung", "Masuk lewat siaran UDP dari server"), BorderLayout.NORTH);
        kartuAktivitas.add(Tema.gulir(daftar), BorderLayout.CENTER);

        JPanel bawah = new JPanel(new GridLayout(1, 2, 16, 0));
        bawah.setOpaque(false);
        bawah.add(kartuLab);
        bawah.add(kartuAktivitas);

        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setOpaque(false);
        p.add(angka, BorderLayout.NORTH);
        p.add(bawah, BorderLayout.CENTER);
        return p;
    }

    private JPanel halamanTabel(Tabel tabel, String judul, Tombol... tombol) {
        JPanel aksi = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        aksi.setOpaque(false);
        aksi.add(Tema.label("Pilih satu baris, lalu", Font.PLAIN, 13, Tema.PUDAR));
        for (Tombol b : tombol)
            aksi.add(b);
        JPanel kepala = new JPanel(new BorderLayout());
        kepala.setOpaque(false);
        kepala.add(Tema.label(judul, Font.BOLD, 16, Tema.TEKS), BorderLayout.WEST);
        kepala.add(aksi, BorderLayout.EAST);

        Kartu k = new Kartu(new BorderLayout(0, 14), 20);
        k.add(kepala, BorderLayout.NORTH);
        k.add(tabel.gulir(), BorderLayout.CENTER);
        return k;
    }

    private static JPanel judulKartu(String judul, String ket) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setOpaque(false);
        p.add(Tema.label(judul, Font.BOLD, 16, Tema.TEKS), BorderLayout.NORTH);
        p.add(Tema.label(ket, Font.PLAIN, 12, Tema.PUDAR), BorderLayout.SOUTH);
        return p;
    }

    private static Tombol tombol(String teks, Tombol.Gaya gaya, Ikon.Jenis ikon, Runnable aksi) {
        Tombol b = new Tombol(teks, gaya, ikon);
        b.addActionListener(e -> aksi.run());
        return b;
    }

    /** Baris aktivitas: titik berwarna sesuai jenis kejadian, teks, dan jam. */
    private static class PenggambarAktivitas extends javax.swing.DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object v, int i, boolean s, boolean f) {
            String[] k = String.valueOf(v).split("\\|", 3);
            Color w = k[1].matches("TERLAMBAT|RUSAK|HILANG|TUTUP|TOLAK") ? Tema.BAHAYA
                    : k[1].matches("MINTA|PENGINGAT|LAPOR") ? Tema.PERINGATAN
                            : k[1].matches("KEMBALI|CEK|SETUJU|PERBAIKI|BEBAS") ? Tema.SUKSES : Tema.INFO;
            String hex = String.format("#%02x%02x%02x", w.getRed(), w.getGreen(), w.getBlue());
            JLabel l = (JLabel) super.getListCellRendererComponent(list, "", i, false, false);
            l.setText("<html><div style='width:360px'><span style='color:" + hex + ";font-size:14px'>●</span>&nbsp; "
                    + k[2] + "<br><span style='color:#94a3b8'>&nbsp;&nbsp;&nbsp;&nbsp;" + k[0]
                    + "</span></div></html>");
            l.setFont(Tema.huruf(Font.PLAIN, 13));
            l.setForeground(Tema.TEKS);
            l.setOpaque(false);
            l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.HOVER),
                    BorderFactory.createEmptyBorder(8, 2, 8, 2)));
            return l;
        }
    }

    // =====================================================================
    // AKSI (MODUL 3: komunikasi di thread terpisah supaya layar tidak hang)
    // =====================================================================
    private void diLatar(Runnable tugas) {
        new Thread(tugas, "Petugas").start();
    }

    private void aksi(Tabel tabel, String perintah) {
        String id = tabel.nilaiTerpilih(0);
        if (id == null) {
            notifikasi.tampil("Pilih dulu satu baris di tabel", Tema.PERINGATAN);
            return;
        }
        kirim(Protokol.gabung(perintah, id));
    }

    private void verifikasi(Tabel tabel, String hasil) {
        String id = tabel.nilaiTerpilih(0);
        if (id == null) {
            notifikasi.tampil("Pilih dulu satu baris di tabel", Tema.PERINGATAN);
            return;
        }
        if (!hasil.equals("BAIK") && !KotakDialog.konfirmasi(this, "Tandai " + id + " sebagai " + hasil.toLowerCase(),
                "Mahasiswa peminjamnya akan langsung diblokir dan tidak bisa meminjam lagi sampai blokirnya dibuka.",
                KotakDialog.Nada.BAHAYA, "Ya, tandai " + hasil.toLowerCase()))
            return;
        kirim(Protokol.gabung("VERIFIKASI", id, hasil));
    }

    private void penutupan() {
        if (!KotakDialog.konfirmasi(this, "Tutup lab sekarang",
                "Barang yang belum kembali akan dicatat dan peminjamnya diblokir. Setelah ini mahasiswa tidak bisa meminjam lagi hari ini.",
                KotakDialog.Nada.PERINGATAN, "Proses penutupan"))
            return;
        kirim("TUTUP");
    }

    private void bukaLab() {
        if (!KotakDialog.konfirmasi(this, "Buka lab lagi",
                "Mahasiswa bisa meminjam lagi. Catatan penutupan tadi (barang tidak kembali dan blokir) tetap tersimpan. "
                        + "Cabut blokir lewat menu Mahasiswa Diblokir kalau perlu.",
                KotakDialog.Nada.SUKSES, "Buka lab"))
            return;
        kirim("BUKA");
    }

    private void kirim(String perintah) {
        diLatar(() -> {
            String b = klien.kirim(perintah);
            SwingUtilities.invokeLater(() -> {
                String[] p = Protokol.pecah(b);
                if (p[0].equals("OK")) {
                    notifikasi.tampil(
                            "Berhasil: " + perintah.split("\\|")[0].toLowerCase() + " " + (p.length > 1 ? p[1] : ""),
                            Tema.SUKSES);
                } else {
                    notifikasi.tampil(p.length > 1 ? p[1] : b, Tema.BAHAYA);
                }
                muatUlang();
            });
        });
    }

    void muatUlang() {
        diLatar(() -> {
            String petugas = klien.kirim("PETUGAS");
            String status = klien.kirim("STATUS");
            String aktif = klien.kirim("PINJAMAN|AKTIF");
            String cek = klien.kirim("PINJAMAN|CEK");
            String lapor = klien.kirim("LAPORAN");
            String blokir = klien.kirim("BLOKIR");
            SwingUtilities.invokeLater(() -> {
                boolean terhubung = status.startsWith("STATUS");
                Siaran.ikutiServer(status); // abaikan siaran dari server LabSync lain di WiFi yang sama
                lencanaServer.atur(terhubung ? "Server " + host : "Server tidak terhubung",
                        terhubung ? Tema.SUKSES : Tema.BAHAYA);
                peringatanIp
                        .setText(petugas.equals("OK") || !terhubung ? " " : "IP ini belum terdaftar sebagai petugas");
                if (terhubung)
                    tampilStatus(status);
                isiData(aktif, cek, lapor, blokir);
            });
        });
    }

    private void tampilStatus(String status) {
        String[] s = Protokol.pecah(status);
        // tombol bergantian: Proses Penutupan saat buka, Buka Lab Lagi setelah ditutup
        // petugas
        boolean ditutupPetugas = s[5].equals(Protokol.DITUTUP_PETUGAS);
        if (tombolBuka.isVisible() != ditutupPetugas) {
            tombolBuka.setVisible(ditutupPetugas);
            tombolTutup.setVisible(!ditutupPetugas);
            bilahAtas.revalidate();
            bilahAtas.repaint();
        }
        if (!s[5].equals("-"))
            lencanaLab.atur("Lab tutup · " + s[5], Tema.BAHAYA);
        else if (s[1].equals("1"))
            lencanaLab.atur("Lab buka · tutup " + s[4] + " (" + s[2] + " menit lagi)", Tema.SUKSES);
        else
            lencanaLab.atur("Lab tutup · jam buka " + s[3] + " - " + s[4], Tema.BAHAYA);
    }

    // =====================================================================
    // DATA
    // =====================================================================
    private static String[][] baris(String balasan) {
        String[] p = Protokol.pecah(balasan);
        if (!p[0].equals("DATA"))
            return new String[0][];
        String[][] hasil = new String[p.length - 1][];
        for (int i = 1; i < p.length; i++)
            hasil[i - 1] = p[i].split(",", -1);
        return hasil;
    }

    private static String teksStatus(String status, String terlambat) {
        switch (status) {
            case "DIPINJAM":
                return terlambat.equals("1") ? "Terlambat" : "Dipinjam";
            case "DIKEMBALIKAN":
                return "Dikembalikan";
            case "TIDAK_KEMBALI":
                return "Tidak kembali";
            case "BARU":
                return "Baru";
            case "SELESAI":
                return "Selesai";
            default:
                return status.charAt(0) + status.substring(1).toLowerCase();
        }
    }

    private void isiData(String aktif, String cek, String lapor, String blokir) {
        Map<String, int[]> perLab = new LinkedHashMap<>(); // lab -> {di luar, perlu cek, laporan}
        for (String[] l : Protokol.LAB)
            perLab.put(l[0], new int[3]);

        tMinta.data().setRowCount(0);
        tPinjam.data().setRowCount(0);
        int menunggu = 0, dipinjam = 0, telat = 0;
        for (String[] k : baris(aktif)) {
            String mhs = k[2] + " · " + k[1];
            if (k[9].equals("MENUNGGU")) {
                menunggu++;
                tMinta.data().addRow(new Object[] { k[0], mhs, k[4], k[5], k[6], k[7] });
            } else if (k[9].equals("DIPINJAM")) {
                dipinjam++;
                if (k[10].equals("1"))
                    telat++;
                perLab.get(k[5])[0]++;
                tPinjam.data()
                        .addRow(new Object[] { k[0], mhs, k[4], k[5], k[6], k[7], k[8], teksStatus(k[9], k[10]) });
            }
        }
        tCek.data().setRowCount(0);
        String[][] perluCek = baris(cek);
        for (String[] k : perluCek) {
            perLab.get(k[5])[1]++;
            if (k[9].equals("TIDAK_KEMBALI"))
                telat++;
            tCek.data().addRow(new Object[] { k[0], k[2] + " · " + k[1], k[4], k[5], teksStatus(k[9], k[10]), k[11] });
        }
        tLapor.data().setRowCount(0);
        int laporanBaru = 0;
        for (String[] k : baris(lapor)) {
            if (k[9].equals("BARU")) {
                laporanBaru++;
                perLab.get(k[5])[2]++;
            }
            tLapor.data().addRow(new Object[] { k[0], k[4], k[5], teksStatus(k[6], "0"), k[7], k[2] + " · " + k[1],
                    k[8], teksStatus(k[9], "0") });
        }
        tBlokir.data().setRowCount(0);
        String[][] dataBlokir = baris(blokir);
        for (String[] k : dataBlokir)
            tBlokir.data().addRow(new Object[] { k[0], k[1], k[2].replace('T', ' ') });

        kMinta.atur(String.valueOf(menunggu));
        kPinjam.atur(String.valueOf(dipinjam));
        kCek.atur(String.valueOf(perluCek.length));
        kTelat.atur(String.valueOf(telat), telat > 0 ? Tema.BAHAYA : Tema.TEKS);
        sidebar.angka("MINTA", menunggu);
        sidebar.angka("PINJAM", dipinjam);
        sidebar.angka("CEK", perluCek.length);
        sidebar.angka("LAPOR", laporanBaru);
        sidebar.angka("BLOKIR", dataBlokir.length);
        gambarPerLab(perLab);
    }

    private void gambarPerLab(Map<String, int[]> perLab) {
        panelPerLab.removeAll();
        for (String[] lab : Protokol.LAB) {
            int[] n = perLab.get(lab[0]);
            JPanel baris = new JPanel(new BorderLayout(12, 0));
            baris.setOpaque(false);
            baris.setAlignmentX(LEFT_ALIGNMENT);
            baris.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            baris.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.HOVER),
                    BorderFactory.createEmptyBorder(12, 0, 12, 0)));
            JPanel nama = new JPanel(new BorderLayout(0, 2));
            nama.setOpaque(false);
            nama.add(Tema.label(lab[1].substring(0, 5), Font.BOLD, 14, Tema.TEKS), BorderLayout.NORTH);
            nama.add(Tema.label(lab[1].substring(6), Font.PLAIN, 12, Tema.PUDAR), BorderLayout.SOUTH);
            JPanel angka = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
            angka.setOpaque(false);
            angka.add(new Lencana(n[0] + " di luar", n[0] > 0 ? Tema.INFO : Tema.PUDAR, false));
            angka.add(new Lencana(n[1] + " perlu cek", n[1] > 0 ? Tema.PERINGATAN : Tema.PUDAR, false));
            angka.add(new Lencana(n[2] + " rusak", n[2] > 0 ? Tema.BAHAYA : Tema.PUDAR, false));
            baris.add(nama, BorderLayout.CENTER);
            baris.add(angka, BorderLayout.EAST);
            panelPerLab.add(baris);
        }
        panelPerLab.add(Box.createVerticalGlue());
        panelPerLab.revalidate();
        panelPerLab.repaint();
    }

    /** MODUL 6: dipanggil dari thread penerima UDP. */
    private void terimaSiaran(String pesan) {
        SwingUtilities.invokeLater(() -> {
            terakhirSiaran = System.currentTimeMillis();
            lencanaUdp.atur("Siaran UDP aktif · " + LocalTime.now().withNano(0), Tema.SUKSES);
            String[] p = Protokol.pecah(pesan);
            if (p[0].equals("STATUS")) {
                tampilStatus(pesan);
            } else if (p[0].equals("EVENT") && !p[1].equals(idEventTerakhir)) {
                idEventTerakhir = p[1];
                aktivitas.add(0, LocalTime.now().withNano(0) + "|" + p[2] + "|" + p[3]);
                if (aktivitas.size() > 60)
                    aktivitas.remove(60);
                if (p[2].matches("MINTA|TERLAMBAT|LAPOR")) {
                    Toolkit.getDefaultToolkit().beep();
                    notifikasi.tampil((p[2].equals("MINTA") ? "Permintaan baru: " : "") + p[3],
                            p[2].equals("MINTA") ? Tema.PERINGATAN : Tema.BAHAYA);
                }
                muatUlang();
            }
        });
    }

    public static void main(String[] args) {
        Tema.pasang();
        String host = args.length > 0 ? args[0] : null;
        if (host == null) {
            Isian fHost = new Isian("Contoh: 192.168.1.10");
            fHost.setText("localhost");
            KotakDialog.Formulir isi = new KotakDialog.Formulir().kolom("IP server", fHost);
            if (!KotakDialog.formulir(null, "Masuk sebagai Petugas",
                    "Isi alamat komputer yang menjalankan LabSync Server.", Ikon.Jenis.PENGGUNA, isi, "Sambungkan",
                    () -> fHost.getText().isBlank() ? "IP server belum diisi" : null)) {
                return;
            }
            host = fHost.getText();
        }
        String hostFinal = host;
        SwingUtilities.invokeLater(() -> {
            PetugasApp app = new PetugasApp(hostFinal.trim());
            try {
                Siaran.dengarkan(app::terimaSiaran, "Penerima-UDP");
            } catch (IOException e) {
                app.lencanaUdp.atur("Gagal membuka siaran UDP", Tema.BAHAYA);
            }
            app.setLocationRelativeTo(null);
            app.setVisible(true);
            app.muatUlang();
        });
    }
}