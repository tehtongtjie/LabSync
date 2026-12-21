package labsync.lab;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import labsync.jaringan.KlienTCP;
import labsync.jaringan.Protokol;
import labsync.jaringan.Siaran;
import labsync.ui.BatangStok;
import labsync.ui.Ikon;
import labsync.ui.Isian;
import labsync.ui.Kartu;
import labsync.ui.KotakDialog;
import labsync.ui.KotakKode;
import labsync.ui.Lencana;
import labsync.ui.Logo;
import labsync.ui.Notifikasi;
import labsync.ui.Pilihan;
import labsync.ui.Radio;
import labsync.ui.Segmen;
import labsync.ui.Tema;
import labsync.ui.Tombol;

// aplikasi yang dipasang di komputer lab, tempat mahasiswa meminjam dan mengembalikan barang
// lab ditentukan saat aplikasi dibuka, sehingga peminjaman dilakukan dari komputer lab, bukan dari HP
// aplikasi ini punya dua layar:
//   layar 1 (awal)       form masuk (NIM dan nama) serta barang lab ini yang sedang dipinjam
//   layar 2 (mahasiswa)  pinjam barang lab ini atau lab lain, kembalikan, lapor kerusakan, keluar
// argumen opsional: [IP server] [kode lab], contoh: localhost L1
public class AplikasiLab extends JFrame {

    // komputer lab dipakai bergantian, jadi mahasiswa dikeluarkan otomatis setelah
    // 3 menit tidak ada aktivitas
    private static final int KELUAR_OTOMATIS_DETIK = 180;

    private final KlienTCP klien;
    // kode lab tempat komputer ini berada, misalnya L1
    private final String lab;

    private final Map<String, String[]> barang = new LinkedHashMap<>(); // id -> kolom barang
    private final List<String[]> pinjamanSaya = new ArrayList<>();
    // nim dan nama mahasiswa yang sedang masuk, null berarti belum ada yang masuk
    private String nim = null;
    private String nama = null;

    // CardLayout untuk berpindah antara layar awal dan layar mahasiswa
    private final CardLayout kartuLayar = new CardLayout();
    private final JPanel layar = new JPanel(kartuLayar);
    private final JLabel jam = Tema.label("--:--:--", Font.BOLD, 18, Tema.TEKS);
    private final Lencana lencanaStatus = new Lencana("Menghubungkan...");
    // banner di atas untuk pengingat jam tutup, notifikasi di bawah untuk hasil
    // aksi
    private final Notifikasi banner = new Notifikasi();
    private final Notifikasi notifikasi = new Notifikasi();
    private final JPanel daftarDipinjamLab = new JPanel();
    private final Isian isianNim = new Isian("Contoh: F1D02310071");
    private final Isian isianNama = new Isian("Nama lengkap");
    private final JLabel sapaan = Tema.label("", Font.BOLD, 22, Tema.TEKS);
    private final JLabel subSapaan = Tema.label("", Font.PLAIN, 13, Tema.TEKS_2);
    private final JLabel infoLab = Tema.label("", Font.PLAIN, 13, Tema.TEKS_2);
    // kartu barang disusun tiga kolom
    private final JPanel gridBarang = new JPanel(new GridLayout(0, 3, 14, 14));
    private final JPanel daftarSaya = new JPanel();
    private final Lencana jumlahSaya = new Lencana("0 / 2", Tema.UTAMA, false);
    private final JLabel labelSiaran = Tema.label(" ", Font.PLAIN, 12, Tema.PUDAR);
    private Segmen pilihLab;

    // dua nilai waktu ini diisi dari thread lain, karena itu dibuat volatile
    private volatile long terakhirSiaran = 0;
    private volatile long terakhirAktif = System.currentTimeMillis();
    // id kabar terakhir, dipakai untuk membuang paket kabar yang sama yang datang
    // lebih dari sekali
    private String idEventTerakhir = "";
    // status lab terakhir dari server, nilai awal ini dipakai sebelum ada balasan
    // dari server
    private String statusLab = "STATUS|0|0|08:00|17:00|-";

    public AplikasiLab(String host, String lab) {
        super("LabSync · Komputer " + Protokol.namaLab(lab));
        this.klien = new KlienTCP(host);
        this.lab = lab;
        getContentPane().setBackground(Tema.LATAR);

        // mendaftarkan kedua layar ke CardLayout
        layar.setOpaque(false);
        layar.add(buatLayarAwal(), "AWAL");
        layar.add(buatLayarMahasiswa(), "MAHASISWA");

        // tempat banner pengingat di bagian atas
        JPanel atasIsi = new JPanel(new BorderLayout());
        atasIsi.setOpaque(false);
        atasIsi.setBorder(BorderFactory.createEmptyBorder(16, 28, 0, 28));
        atasIsi.add(banner);
        atasIsi.setVisible(false); // muncul hanya saat ada pengingat dari server

        // bagian bawah berisi notifikasi dan keterangan status siaran UDP
        JPanel bawah = new JPanel(new BorderLayout(0, 6));
        bawah.setOpaque(false);
        bawah.setBorder(BorderFactory.createEmptyBorder(0, 28, 10, 28));
        bawah.add(notifikasi, BorderLayout.CENTER);
        labelSiaran.setHorizontalAlignment(JLabel.RIGHT);
        bawah.add(labelSiaran, BorderLayout.SOUTH);

        JPanel tengah = new JPanel(new BorderLayout());
        tengah.setOpaque(false);
        tengah.add(atasIsi, BorderLayout.NORTH);
        tengah.add(layar, BorderLayout.CENTER);
        tengah.add(bawah, BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(buatBilahAtas(), BorderLayout.NORTH);
        add(tengah, BorderLayout.CENTER);
        setSize(1240, 800);
        setMinimumSize(new Dimension(1050, 680));
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // setiap gerakan mouse atau ketikan di mana pun dalam aplikasi dianggap masih
        // dipakai
        Toolkit.getDefaultToolkit().addAWTEventListener(e -> terakhirAktif = System.currentTimeMillis(),
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
        // timer 1 detik untuk jam, status lab, dan keluar otomatis
        new Timer(1000, e -> tiapDetik()).start();
        // data dimuat ulang tiap 10 detik sebagai cadangan kalau ada siaran UDP yang
        // terlewat
        new Timer(10000, e -> muatUlang()).start();
    }

    // =====================================================================
    // bilah atas: logo, nama lab, jam, dan status lab
    // =====================================================================
    private JPanel buatBilahAtas() {
        JPanel kiri = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        kiri.setOpaque(false);
        kiri.add(new Logo(34));
        kiri.add(Tema.label("LabSync", Font.BOLD, 18, Tema.TEKS));
        JLabel garis = Tema.label("/", Font.PLAIN, 18, Tema.GARIS_TEBAL);
        kiri.add(garis);
        kiri.add(Tema.label(Protokol.namaLab(lab), Font.PLAIN, 16, Tema.TEKS_2));

        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        kanan.setOpaque(false);
        kanan.add(lencanaStatus);
        jam.setIcon(new Ikon(Ikon.Jenis.JAM, 18, Tema.TEKS_2));
        jam.setIconTextGap(8);
        kanan.add(jam);

        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Tema.PERMUKAAN);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.GARIS),
                BorderFactory.createEmptyBorder(14, 22, 14, 26)));
        p.add(kiri, BorderLayout.WEST);
        p.add(kanan, BorderLayout.EAST);
        return p;
    }

    // =====================================================================
    // layar 1: layar awal
    // =====================================================================

    // layar awal berisi form masuk di kiri dan daftar barang lab ini yang sedang
    // dipinjam di kanan
    private JPanel buatLayarAwal() {
        // bagian atas form: lencana nama lab, judul, dan keterangan singkat
        Kartu form = new Kartu(new BorderLayout(0, 22), 32);
        JPanel atas = new JPanel(new BorderLayout(0, 6));
        atas.setOpaque(false);
        JPanel teksAtas = new JPanel(new BorderLayout(0, 6));
        teksAtas.setOpaque(false);
        teksAtas.add(Tema.label("Selamat datang", Font.BOLD, 26, Tema.TEKS), BorderLayout.NORTH);
        teksAtas.add(Tema.label("<html>Masukkan identitasmu untuk meminjam atau mengembalikan barang.</html>",
                Font.PLAIN, 14, Tema.TEKS_2), BorderLayout.SOUTH);
        // lencana nama lab dibungkus FlowLayout supaya tidak melar selebar form
        JPanel bungkusLencana = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bungkusLencana.setOpaque(false);
        bungkusLencana.add(new Lencana(Protokol.namaLab(lab), Tema.UTAMA, false));
        atas.add(bungkusLencana, BorderLayout.NORTH);
        atas.add(teksAtas, BorderLayout.CENTER);

        // kolom isian NIM dan nama disusun dari daftar campuran:
        // String menjadi label, Integer menjadi jarak kosong, dan komponen lain dipakai
        // apa adanya
        JPanel isian = new JPanel();
        isian.setOpaque(false);
        isian.setLayout(new BoxLayout(isian, BoxLayout.Y_AXIS));
        for (Object o : new Object[] { "NIM", isianNim, 16, "Nama", isianNama }) {
            javax.swing.JComponent c = o instanceof String ? Tema.label((String) o, Font.BOLD, 13, Tema.TEKS)
                    : o instanceof Integer ? (javax.swing.JComponent) Box.createVerticalStrut((Integer) o)
                            : (javax.swing.JComponent) o;
            c.setAlignmentX(LEFT_ALIGNMENT);
            // tinggi kolom isian dikunci supaya tidak ikut memanjang
            if (c instanceof Isian)
                c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
            if (o instanceof String)
                c.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
            isian.add(c);
        }
        // Enter di kolom NIM pindah ke kolom nama, Enter di kolom nama langsung masuk
        isianNama.addActionListener(e -> masuk());
        isianNim.addActionListener(e -> isianNama.requestFocus());

        Tombol masuk = new Tombol("Masuk", Tombol.Gaya.PRIMER, Ikon.Jenis.PENGGUNA);
        masuk.setFont(Tema.huruf(Font.BOLD, 15));
        masuk.setBorder(BorderFactory.createEmptyBorder(13, 16, 13, 16));
        masuk.addActionListener(e -> masuk());

        // daftar aturan peminjaman di bagian bawah form
        JPanel aturan = new JPanel(new GridLayout(0, 1, 0, 8));
        aturan.setOpaque(false);
        aturan.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.GARIS),
                BorderFactory.createEmptyBorder(18, 0, 0, 0)));
        aturan.add(Tema.label("ATURAN PEMINJAMAN", Font.BOLD, 11, Tema.PUDAR));
        for (String a : new String[] { "Maksimal " + Protokol.MAKS_PINJAM_PER_MAHASISWA + " barang per mahasiswa",
                "Semua barang wajib kembali sebelum lab tutup",
                "Barang dari lab lain perlu persetujuan petugas",
                "Komputer, keyboard, dan mouse tidak boleh dibawa",
                "Tidak kembali, rusak, atau hilang = akun diblokir" }) {
            JLabel l = Tema.label(a, Font.PLAIN, 13, Tema.TEKS_2);
            l.setIcon(new Ikon(Ikon.Jenis.CEK, 15, Tema.SUKSES));
            l.setIconTextGap(10);
            aturan.add(l);
        }

        // susunan form dari atas ke bawah: judul, isian, tombol masuk, lalu aturan
        JPanel tengahForm = new JPanel(new BorderLayout(0, 20));
        tengahForm.setOpaque(false);
        JPanel isianDanTombol = new JPanel(new BorderLayout(0, 20));
        isianDanTombol.setOpaque(false);
        isianDanTombol.add(isian, BorderLayout.CENTER);
        isianDanTombol.add(masuk, BorderLayout.SOUTH);
        tengahForm.add(isianDanTombol, BorderLayout.NORTH);
        tengahForm.add(aturan, BorderLayout.SOUTH);
        form.add(atas, BorderLayout.NORTH);
        form.add(tengahForm, BorderLayout.CENTER);
        // lebar form tetap 460 px, tingginya mengikuti jendela
        form.setPreferredSize(new Dimension(460, 0));

        // kartu kanan berisi barang dari lab ini yang sedang di luar, diisi lewat
        // gambarDipinjamLab()
        daftarDipinjamLab.setOpaque(false);
        daftarDipinjamLab.setLayout(new BoxLayout(daftarDipinjamLab, BoxLayout.Y_AXIS));
        Kartu info = new Kartu(new BorderLayout(0, 16), 24);
        info.add(judul("Sedang dipinjam dari lab ini", "Diperbarui otomatis lewat siaran dari server"),
                BorderLayout.NORTH);
        info.add(Tema.gulir(daftarDipinjamLab), BorderLayout.CENTER);

        JPanel p = new JPanel(new BorderLayout(20, 0));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(20, 28, 14, 28));
        p.add(form, BorderLayout.WEST);
        p.add(info, BorderLayout.CENTER);
        return p;
    }

    // judul kartu dengan keterangan kecil di bawahnya, keterangan boleh null
    private static JPanel judul(String teks, String ket) {
        JPanel p = new JPanel(new BorderLayout(0, 3));
        p.setOpaque(false);
        p.add(Tema.label(teks, Font.BOLD, 17, Tema.TEKS), BorderLayout.NORTH);
        if (ket != null)
            p.add(Tema.label(ket, Font.PLAIN, 13, Tema.PUDAR), BorderLayout.SOUTH);
        return p;
    }

    // =====================================================================
    // layar 2: layar mahasiswa
    // =====================================================================
    private JPanel buatLayarMahasiswa() {
        // bagian kepala: sapaan di kiri, tombol lapor dan keluar di kanan
        Tombol lapor = new Tombol("Lapor Kerusakan", Tombol.Gaya.SEKUNDER, Ikon.Jenis.PERINGATAN);
        lapor.addActionListener(e -> laporKerusakan());
        Tombol keluar = new Tombol("Selesai & Keluar", Tombol.Gaya.SEKUNDER, Ikon.Jenis.KELUAR);
        keluar.addActionListener(e -> keluar("Terima kasih, sampai jumpa!"));
        JPanel tombol = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        tombol.setOpaque(false);
        tombol.add(lapor);
        tombol.add(keluar);
        JPanel teksSapaan = new JPanel(new BorderLayout(0, 3));
        teksSapaan.setOpaque(false);
        teksSapaan.add(sapaan, BorderLayout.NORTH);
        teksSapaan.add(subSapaan, BorderLayout.SOUTH);
        JPanel kepala = new JPanel(new BorderLayout());
        kepala.setOpaque(false);
        kepala.add(teksSapaan, BorderLayout.WEST);
        kepala.add(tombol, BorderLayout.EAST);

        // pilihan lab, lab tempat komputer ini berada diberi tanda "(lab ini)" dan
        // dipilih sejak awal
        String[] nama = new String[Protokol.LAB.length];
        int indeksLabIni = 0;
        for (int i = 0; i < nama.length; i++) {
            nama[i] = Protokol.LAB[i][1].substring(0, 5) + (Protokol.LAB[i][0].equals(lab) ? "  (lab ini)" : "");
            if (Protokol.LAB[i][0].equals(lab))
                indeksLabIni = i;
        }
        // setiap lab diganti, kartu barangnya digambar ulang
        pilihLab = new Segmen(nama, i -> gambarBarang());
        pilihLab.pilih(indeksLabIni);
        JPanel barisLab = new JPanel(new BorderLayout(16, 0));
        barisLab.setOpaque(false);
        JPanel bungkusSegmen = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bungkusSegmen.setOpaque(false);
        bungkusSegmen.add(pilihLab);
        barisLab.add(bungkusSegmen, BorderLayout.WEST);
        barisLab.add(infoLab, BorderLayout.CENTER);

        // kartu barang ditaruh di panel yang lebarnya mengikuti layar supaya hanya bisa
        // digulir ke bawah
        gridBarang.setOpaque(false);
        JPanel bungkusGrid = new PanelIkutLebar();
        bungkusGrid.setOpaque(false);
        bungkusGrid.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 14));
        bungkusGrid.add(gridBarang, BorderLayout.NORTH);

        JPanel kiri = new JPanel(new BorderLayout(0, 16));
        kiri.setOpaque(false);
        kiri.add(barisLab, BorderLayout.NORTH);
        kiri.add(Tema.gulir(bungkusGrid), BorderLayout.CENTER);

        // panel kanan berisi daftar pinjaman milik mahasiswa yang sedang masuk
        daftarSaya.setOpaque(false);
        daftarSaya.setLayout(new BoxLayout(daftarSaya, BoxLayout.Y_AXIS));
        JPanel kepalaSaya = new JPanel(new BorderLayout());
        kepalaSaya.setOpaque(false);
        kepalaSaya.add(Tema.label("Pinjaman saya", Font.BOLD, 17, Tema.TEKS), BorderLayout.WEST);
        kepalaSaya.add(jumlahSaya, BorderLayout.EAST);
        Kartu kanan = new Kartu(new BorderLayout(0, 14), 20);
        kanan.add(kepalaSaya, BorderLayout.NORTH);
        kanan.add(Tema.gulir(daftarSaya), BorderLayout.CENTER);
        kanan.setPreferredSize(new Dimension(370, 0));

        JPanel badan = new JPanel(new BorderLayout(20, 0));
        badan.setOpaque(false);
        badan.add(kiri, BorderLayout.CENTER);
        badan.add(kanan, BorderLayout.EAST);

        JPanel p = new JPanel(new BorderLayout(0, 20));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(20, 28, 14, 28));
        p.add(kepala, BorderLayout.NORTH);
        p.add(badan, BorderLayout.CENTER);
        return p;
    }

    // kode lab yang sedang dipilih di Segmen, misalnya L2
    private String labTerpilih() {
        return Protokol.LAB[pilihLab.terpilih()][0];
    }

    // menggambar ulang kartu barang untuk lab yang dipilih, hanya barang yang boleh
    // dipinjam yang ditampilkan
    // urutan kolom barang: id, lab, kode, nama, jumlah, tersedia, kategori,
    // maksJam, rusak
    private void gambarBarang() {
        gridBarang.removeAll();
        String labBarang = labTerpilih();
        // lintas berarti mahasiswa memilih barang dari lab lain
        boolean lintas = !labBarang.equals(lab);
        String[] st = Protokol.pecah(statusLab);
        boolean labBuka = st[1].equals("1");
        infoLab.setText(lintas ? "Barang dari lab lain perlu persetujuan petugas di prodi"
                : "Barang di lab ini langsung bisa dipinjam");
        infoLab.setIcon(new Ikon(lintas ? Ikon.Jenis.PERINGATAN : Ikon.Jenis.SETUJU, 16,
                lintas ? Tema.PERINGATAN : Tema.SUKSES));
        infoLab.setIconTextGap(8);
        for (String[] k : barang.values()) {
            // lewati barang dari lab lain dan barang tetap seperti komputer
            if (!k[1].equals(labBarang) || !k[6].equals("PINJAM"))
                continue;
            int ada = Integer.parseInt(k[5]), total = Integer.parseInt(k[4]);

            // bagian atas kartu: kotak kode barang, nama, dan jumlah yang tersedia
            Kartu kartu = new Kartu(new BorderLayout(0, 14), 18);
            JPanel atas = new JPanel(new BorderLayout(12, 0));
            atas.setOpaque(false);
            atas.add(new KotakKode(k[2], 44), BorderLayout.WEST);
            JPanel teks = new JPanel(new BorderLayout(0, 3));
            teks.setOpaque(false);
            teks.add(Tema.label(k[3], Font.BOLD, 14, Tema.TEKS), BorderLayout.NORTH);
            teks.add(Tema.label(ada + " dari " + total + " tersedia", Font.PLAIN, 12, Tema.TEKS_2), BorderLayout.SOUTH);
            atas.add(teks, BorderLayout.CENTER);

            // bagian bawah kartu: batang stok dan tombol pinjam
            BatangStok batang = new BatangStok();
            batang.atur(ada, total);
            // teks tombol menyesuaikan keadaan: lab tutup, stok habis, pinjam lintas lab,
            // atau pinjam biasa
            Tombol pinjam = new Tombol(!labBuka ? "Lab tutup" : ada <= 0 ? "Habis" : lintas ? "Minta Pinjam" : "Pinjam",
                    lintas ? Tombol.Gaya.SEKUNDER : Tombol.Gaya.PRIMER);
            // tombol hanya bisa diklik kalau lab buka dan stok masih ada
            // ini hanya pengaman tampilan, keputusan akhirnya tetap di server
            pinjam.setEnabled(labBuka && ada > 0);
            pinjam.addActionListener(e -> pinjam(k[0], k[3]));
            JPanel bawah = new JPanel(new BorderLayout(0, 14));
            bawah.setOpaque(false);
            bawah.add(batang, BorderLayout.NORTH);
            bawah.add(pinjam, BorderLayout.SOUTH);

            kartu.add(atas, BorderLayout.NORTH);
            kartu.add(bawah, BorderLayout.SOUTH);
            gridBarang.add(kartu);
        }
        gridBarang.revalidate();
        gridBarang.repaint();
    }

    // menggambar ulang daftar pinjaman milik mahasiswa yang sedang masuk
    // urutan kolom baris pinjaman ada di komentar kelas Protokol
    private void gambarPinjamanSaya() {
        daftarSaya.removeAll();
        int aktif = 0;
        for (String[] k : pinjamanSaya) {
            String status = k[9];
            // pinjaman yang sudah selesai atau ditolak tidak perlu ditampilkan lagi
            if (status.equals("SELESAI") || status.equals("DITOLAK"))
                continue;
            // yang dihitung ke batas 2 barang hanya yang masih dipegang mahasiswa
            if (!status.equals("DIKEMBALIKAN") && !status.equals("RUSAK") && !status.equals("HILANG"))
                aktif++;

            JPanel item = new JPanel(new BorderLayout(12, 10));
            item.setOpaque(false);
            item.setAlignmentX(LEFT_ALIGNMENT);
            item.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.HOVER),
                    BorderFactory.createEmptyBorder(12, 0, 14, 0)));
            JPanel teks = new JPanel(new BorderLayout(0, 3));
            teks.setOpaque(false);
            teks.add(Tema.label(k[4], Font.BOLD, 14, Tema.TEKS), BorderLayout.NORTH);
            teks.add(Tema.label(k[0] + " · " + Protokol.namaLab(k[5]).substring(0, 5) + " · batas " + k[8], Font.PLAIN,
                    12, Tema.TEKS_2), BorderLayout.SOUTH);
            // substring(3) mengambil kode barang dari id, misalnya L1-LCD menjadi LCD
            item.add(new KotakKode(k[3].substring(3), 40), BorderLayout.WEST);
            item.add(teks, BorderLayout.CENTER);

            // bagian bawah item: lencana status di kiri, tombol Kembalikan di kanan kalau
            // masih bisa dikembalikan
            JPanel bawah = new JPanel(new BorderLayout());
            bawah.setOpaque(false);
            JPanel kiriBawah = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
            kiriBawah.setOpaque(false);
            kiriBawah.add(new Lencana(teksStatus(status, k[10].equals("1"))));
            bawah.add(kiriBawah, BorderLayout.WEST);
            if (status.equals("DIPINJAM") || status.equals("TIDAK_KEMBALI")) {
                Tombol kembali = new Tombol("Kembalikan", Tombol.Gaya.SUKSES).kecil();
                kembali.addActionListener(e -> kembalikan(k[0], k[4]));
                bawah.add(kembali, BorderLayout.EAST);
            }
            item.add(bawah, BorderLayout.SOUTH);
            // tinggi item dikunci supaya tidak melar di dalam BoxLayout
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, item.getPreferredSize().height));
            daftarSaya.add(item);
        }
        // pesan khusus kalau belum ada pinjaman sama sekali
        if (daftarSaya.getComponentCount() == 0) {
            JLabel kosong = Tema.label("<html><div style='width:250px'>Belum ada barang yang kamu pinjam. "
                    + "Pilih barang di sebelah kiri untuk mulai.</div></html>", Font.PLAIN, 13, Tema.PUDAR);
            kosong.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
            daftarSaya.add(kosong);
        }
        // lencana jumlah berubah oranye kalau sudah mencapai batas maksimal
        jumlahSaya.atur(aktif + " / " + Protokol.MAKS_PINJAM_PER_MAHASISWA,
                aktif >= Protokol.MAKS_PINJAM_PER_MAHASISWA ? Tema.PERINGATAN : Tema.UTAMA);
        daftarSaya.revalidate();
        daftarSaya.repaint();
    }

    // mengubah kode status dari server menjadi teks yang mudah dipahami mahasiswa
    static String teksStatus(String status, boolean terlambat) {
        switch (status) {
            case "MENUNGGU":
                return "Menunggu persetujuan";
            case "DIPINJAM":
                return terlambat ? "Terlambat" : "Dipinjam";
            case "DIKEMBALIKAN":
                return "Dikembalikan, dicek petugas";
            case "TIDAK_KEMBALI":
                return "Tidak kembali";
            case "RUSAK":
                return "Rusak";
            case "HILANG":
                return "Hilang";
            default:
                return status;
        }
    }

    // mengisi daftar di layar awal dengan barang dari lab ini yang sedang di luar
    private void gambarDipinjamLab(String balasan) {
        daftarDipinjamLab.removeAll();
        String[] p = Protokol.pecah(balasan);
        // bagian pertama adalah kata DATA, jadi perulangan dimulai dari indeks 1
        for (int i = 1; i < p.length; i++) {
            String[] k = p[i].split(",");
            // hanya barang yang lab asalnya sama dengan lab komputer ini
            if (!k[5].equals(lab))
                continue;
            JPanel baris = new JPanel(new BorderLayout(14, 0));
            baris.setOpaque(false);
            baris.setAlignmentX(LEFT_ALIGNMENT);
            baris.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
            baris.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.HOVER),
                    BorderFactory.createEmptyBorder(12, 0, 12, 0)));
            // keterangan berisi nama peminjam, batas kembali, dan lab tujuan kalau
            // barangnya dibawa ke lab lain
            JPanel teks = new JPanel(new BorderLayout(0, 3));
            teks.setOpaque(false);
            teks.add(Tema.label(k[4], Font.BOLD, 14, Tema.TEKS), BorderLayout.NORTH);
            teks.add(
                    Tema.label(
                            k[2] + " · batas " + k[8]
                                    + (k[6].equals(lab) ? ""
                                            : " · dibawa ke " + Protokol.namaLab(k[6]).substring(0, 5)),
                            Font.PLAIN, 12, Tema.TEKS_2),
                    BorderLayout.SOUTH);
            // GridBagLayout dipakai supaya lencana status berada di tengah secara tegak
            JPanel kanan = new JPanel(new GridBagLayout());
            kanan.setOpaque(false);
            kanan.add(new Lencana(teksStatus(k[9], k[10].equals("1"))));
            baris.add(new KotakKode(k[3].substring(3), 40), BorderLayout.WEST);
            baris.add(teks, BorderLayout.CENTER);
            baris.add(kanan, BorderLayout.EAST);
            daftarDipinjamLab.add(baris);
        }
        if (daftarDipinjamLab.getComponentCount() == 0) {
            JLabel kosong = Tema.label("Semua barang ada di tempat.", Font.PLAIN, 14, Tema.PUDAR);
            kosong.setIcon(new Ikon(Ikon.Jenis.SETUJU, 18, Tema.SUKSES));
            kosong.setIconTextGap(10);
            daftarDipinjamLab.add(kosong);
        }
        daftarDipinjamLab.revalidate();
        daftarDipinjamLab.repaint();
    }

    // =====================================================================
    // aksi (modul 3: komunikasi jaringan di thread terpisah agar layar tidak hang)
    // =====================================================================

    // menjalankan tugas di thread baru, dipakai untuk semua komunikasi ke server
    private void diLatar(Runnable tugas) {
        new Thread(tugas, "AplikasiLab-" + lab).start();
    }

    // mengambil data terbaru dari server lalu memperbarui tampilan
    void muatUlang() {
        diLatar(() -> {
            String daftar = klien.kirim("DAFTAR");
            String status = klien.kirim("STATUS");
            String aktif = klien.kirim("PINJAMAN|AKTIF");
            // pinjaman milik mahasiswa hanya diambil kalau ada yang sedang masuk
            String saya = nim == null ? null : klien.kirim("PINJAMAN|NIM:" + nim);
            // perubahan tampilan harus dijalankan di thread GUI, karena itu dibungkus
            // invokeLater
            SwingUtilities.invokeLater(() -> {
                isiBarang(daftar);
                if (status.startsWith("STATUS")) {
                    statusLab = status;
                    Siaran.ikutiServer(status); // abaikan siaran dari server LabSync lain di WiFi yang sama
                }
                if (nim != null)
                    gambarBarang();
                if (aktif.startsWith("DATA"))
                    gambarDipinjamLab(aktif);
                // nim dicek lagi karena bisa saja mahasiswa sudah keluar selama menunggu
                // balasan server
                if (saya != null && nim != null)
                    isiPinjamanSaya(saya);
            });
        });
    }

    // mahasiswa masuk dengan NIM dan nama, tanpa password karena hanya bisa dari
    // komputer lab
    private void masuk() {
        // isian dibersihkan dari karakter pemisah, NIM diubah ke huruf besar supaya
        // penulisannya seragam
        String n = Protokol.bersihkan(isianNim.getText()).toUpperCase();
        String nm = Protokol.bersihkan(isianNama.getText());
        if (n.isEmpty() || nm.isEmpty()) {
            notifikasi.tampil("NIM dan nama wajib diisi", Tema.PERINGATAN);
            return;
        }
        nim = n;
        nama = nm;
        sapaan.setText("Halo, " + nama);
        subSapaan.setText(nim + " · meminjam dari komputer " + Protokol.namaLab(lab));
        kartuLayar.show(layar, "MAHASISWA");
        notifikasi.sembunyi();
        gambarBarang();
        muatUlang();
    }

    // mengosongkan data mahasiswa lalu kembali ke layar awal supaya orang
    // berikutnya tidak memakai akun yang sama
    private void keluar(String pesan) {
        nim = null;
        nama = null;
        pinjamanSaya.clear();
        isianNim.setText("");
        isianNama.setText("");
        kartuLayar.show(layar, "AWAL");
        notifikasi.tampil(pesan, Tema.UTAMA);
    }

    // mengirim permintaan pinjam ke server
    private void pinjam(String barangId, String namaBarang) {
        // nim dan nama disalin dulu supaya tetap benar walaupun mahasiswa keluar
        // sebelum balasan datang
        String n = nim, nm = nama;
        diLatar(() -> {
            String b = klien.kirim(Protokol.gabung("PINJAM", n, nm, lab, barangId));
            String saya = klien.kirim("PINJAMAN|NIM:" + n);
            SwingUtilities.invokeLater(() -> {
                String[] p = Protokol.pecah(b);
                if (p[0].equals("OK") && p[2].equals("MENUNGGU")) {
                    // pinjam lintas lab, barangnya belum boleh diambil sebelum disetujui petugas
                    notifikasi.tampil(
                            "Permintaan " + namaBarang
                                    + " dikirim ke petugas. Tunggu persetujuan sebelum mengambil barang.",
                            Tema.PERINGATAN);
                } else if (p[0].equals("OK")) {
                    notifikasi.tampil(
                            namaBarang + " berhasil dipinjam (" + p[1] + "). Kembalikan sebelum pukul " + p[3] + ".",
                            Tema.SUKSES);
                } else if (p[0].equals("HABIS")) {
                    // terjadi kalau unit terakhir sudah lebih dulu dipinjam orang lain
                    notifikasi.tampil(namaBarang + " habis, keduluan peminjam lain.", Tema.BAHAYA);
                } else {
                    notifikasi.tampil(p.length > 1 ? p[1] : b, Tema.BAHAYA);
                }
                isiPinjamanSaya(saya);
            });
        });
    }

    // menampilkan dialog pengembalian, mahasiswa memilih kondisi barang lalu
    // menulis catatan kalau rusak
    private void kembalikan(String id, String namaBarang) {
        Radio baik = new Radio("Baik, tidak ada masalah", true);
        Radio rusak = new Radio("Ada kerusakan", false);
        // ButtonGroup supaya hanya satu pilihan kondisi yang bisa dipilih
        ButtonGroup g = new ButtonGroup();
        g.add(baik);
        g.add(rusak);
        Isian catatan = new Isian("Contoh: kabel HDMI terkelupas");
        KotakDialog.Formulir isi = new KotakDialog.Formulir()
                .kolom("Kondisi barang", baik).jarak(8).tambah(rusak)
                .kolom("Catatan (wajib kalau rusak)", catatan)
                .catatan("Petugas akan mengecek lewat CCTV atau saat mengunci lab.");
        // catatan wajib diisi kalau memilih rusak, kalau kosong dialog tidak bisa
        // ditutup
        if (!KotakDialog.formulir(this, "Kembalikan " + namaBarang,
                "Taruh barang kembali di tempatnya, lalu pilih kondisinya.", Ikon.Jenis.KOTAK, isi, "Kembalikan",
                () -> rusak.isSelected() && catatan.getText().isBlank() ? "Jelaskan kerusakannya di kolom catatan"
                        : null)) {
            return;
        }
        String n = nim;
        diLatar(() -> {
            String b = klien.kirim(Protokol.gabung("KEMBALI", id, n, rusak.isSelected() ? "RUSAK" : "BAIK",
                    Protokol.bersihkan(catatan.getText())));
            String saya = klien.kirim("PINJAMAN|NIM:" + n);
            SwingUtilities.invokeLater(() -> {
                String[] p = Protokol.pecah(b);
                notifikasi.tampil(p[0].equals("OK") ? namaBarang + " dikembalikan. " + p[2] + "." : p[1],
                        p[0].equals("OK") ? Tema.SUKSES : Tema.BAHAYA);
                isiPinjamanSaya(saya);
            });
        });
    }

    // menampilkan dialog laporan kerusakan untuk barang di lab ini, termasuk barang
    // tetap seperti komputer
    private void laporKerusakan() {
        Pilihan pilih = new Pilihan();
        // id barang disimpan terpisah dengan urutan yang sama seperti isi dropdown
        List<String> ids = new ArrayList<>();
        for (String[] k : barang.values()) {
            if (!k[1].equals(lab))
                continue;
            pilih.addItem(k[3]);
            ids.add(k[0]);
        }
        Isian ket = new Isian("Misalnya: PC nomor 12 tidak menyala");
        KotakDialog.Formulir isi = new KotakDialog.Formulir()
                .kolom("Barang di " + Protokol.namaLab(lab), pilih)
                .kolom("Keterangan", ket);
        if (!KotakDialog.formulir(this, "Lapor kerusakan",
                "Laporan langsung masuk ke petugas lab.", Ikon.Jenis.PERINGATAN, isi, "Kirim laporan",
                () -> pilih.getSelectedIndex() < 0 ? "Belum ada barang yang bisa dipilih"
                        : ket.getText().isBlank() ? "Tulis dulu kerusakannya" : null)) {
            return;
        }
        String barangId = ids.get(pilih.getSelectedIndex());
        String n = nim, nm = nama;
        diLatar(() -> {
            String b = klien.kirim(Protokol.gabung("LAPOR", n, nm, barangId, Protokol.bersihkan(ket.getText())));
            SwingUtilities.invokeLater(() -> {
                String[] p = Protokol.pecah(b);
                notifikasi.tampil(p[0].equals("OK") ? "Laporan " + p[1] + " terkirim ke petugas. Terima kasih!" : p[1],
                        p[0].equals("OK") ? Tema.SUKSES : Tema.BAHAYA);
            });
        });
    }

    // =====================================================================
    // data
    // =====================================================================

    // menyimpan daftar barang dari balasan DAFTAR ke map barang
    private void isiBarang(String balasan) {
        String[] p = Protokol.pecah(balasan);
        // balasan yang bukan BARANG berarti ada masalah, misalnya server tidak
        // tersambung
        if (!p[0].equals("BARANG")) {
            notifikasi.tampil(p.length > 1 ? p[1] : balasan, Tema.BAHAYA);
            return;
        }
        barang.clear();
        for (int i = 1; i < p.length; i++) {
            String[] k = p[i].split(",");
            barang.put(k[0], k);
        }
        if (nim != null)
            gambarBarang();
    }

    // menyimpan daftar pinjaman milik mahasiswa lalu menggambar ulang panel kanan
    private void isiPinjamanSaya(String balasan) {
        String[] p = Protokol.pecah(balasan);
        if (!p[0].equals("DATA"))
            return;
        pinjamanSaya.clear();
        for (int i = 1; i < p.length; i++)
            pinjamanSaya.add(p[i].split(","));
        gambarPinjamanSaya();
    }

    // dijalankan setiap detik oleh Timer
    private void tiapDetik() {
        jam.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        // memperbarui lencana status lab di bilah atas
        // isi status: STATUS|buka|menitMenujuTutup|jamBuka|jamTutup|alasanTutup|sesi
        String[] s = Protokol.pecah(statusLab);
        if (!s[5].equals("-"))
            lencanaStatus.atur("Tutup · " + s[5], Tema.BAHAYA);
        else if (s[1].equals("1"))
            lencanaStatus.atur("Buka · tutup " + s[4] + " (" + s[2] + " menit lagi)", Tema.SUKSES);
        else
            lencanaStatus.atur("Tutup · buka " + s[3] + " - " + s[4], Tema.BAHAYA);

        // server mengirim status tiap 2 detik, jadi lebih dari 6 detik tanpa siaran
        // dianggap terputus
        if (terakhirSiaran > 0 && System.currentTimeMillis() - terakhirSiaran > 6000) {
            labelSiaran.setForeground(Tema.BAHAYA);
            labelSiaran.setText("Siaran UDP tidak terdeteksi (server mati atau beda jaringan)");
        }
        // keluar otomatis kalau mahasiswa tidak melakukan apa pun selama 3 menit
        if (nim != null && System.currentTimeMillis() - terakhirAktif > KELUAR_OTOMATIS_DETIK * 1000L) {
            keluar("Keluar otomatis karena tidak ada aktivitas selama " + (KELUAR_OTOMATIS_DETIK / 60) + " menit.");
        }
    }

    // modul 6: dipanggil setiap ada paket UDP masuk, dijalankan dari thread
    // penerima siaran
    private void terimaSiaran(String pesan) {
        // dipindah ke thread GUI karena isinya mengubah tampilan
        SwingUtilities.invokeLater(() -> {
            terakhirSiaran = System.currentTimeMillis();
            labelSiaran.setForeground(Tema.PUDAR);
            labelSiaran.setText("●  Terhubung · siaran UDP " + LocalTime.now().withNano(0));
            String[] p = Protokol.pecah(pesan);
            switch (p[0]) {
                case "STATUS":
                    // kartu barang hanya digambar ulang kalau status buka atau tutupnya berubah
                    boolean bukaBerubah = !Protokol.pecah(statusLab)[1].equals(p[1]);
                    statusLab = pesan;
                    if (bukaBerubah && nim != null)
                        gambarBarang(); // tombol Pinjam ikut terkunci saat lab tutup
                    break;
                case "STOK":
                    // memperbarui angka tersedia setiap barang, isinya STOK|id,tersedia,jumlah|...
                    boolean berubah = false;
                    for (int i = 1; i < p.length; i++) {
                        String[] k = p[i].split(",");
                        String[] b = barang.get(k[0]);
                        if (b != null && !b[5].equals(k[1])) {
                            b[5] = k[1];
                            berubah = true;
                        }
                    }
                    // digambar ulang hanya kalau ada stok yang benar-benar berubah
                    if (berubah && nim != null)
                        gambarBarang();
                    break;
                case "EVENT":
                    if (p[1].equals(idEventTerakhir))
                        return; // paket yang sama datang lagi dari jaringan lain
                    idEventTerakhir = p[1];
                    // pengingat dan kabar lab tutup ditampilkan sebagai banner yang tetap di atas
                    if (p[2].equals("PENGINGAT") || p[2].equals("TUTUP")) {
                        // teks TUTUP berisi nama file laporan untuk petugas, mahasiswa cukup tahu lab
                        // tutup
                        String teks = p[2].equals("TUTUP")
                                ? "Lab sudah ditutup. Peminjaman tidak bisa dilakukan sampai lab dibuka lagi."
                                : p[3];
                        banner.getParent().setVisible(true);
                        banner.tampil(teks, p[2].equals("TUTUP") ? Tema.BAHAYA : Tema.PERINGATAN, true);
                        Toolkit.getDefaultToolkit().beep();
                    }
                    // lab dibuka lagi oleh petugas, banner disembunyikan
                    if (p[2].equals("BUKA")) {
                        banner.sembunyi();
                        banner.getParent().setVisible(false);
                        if (nim != null)
                            notifikasi.tampil(p[3], Tema.SUKSES);
                    }
                    // kabar persetujuan lintas lab, mahasiswanya dikenali dari nama yang tertulis
                    // di dalam kurung
                    if (nim != null && (p[2].equals("SETUJU") || p[2].equals("TOLAK"))
                            && p[3].contains("(" + nama + ")")) {
                        notifikasi.tampil(
                                p[2].equals("SETUJU") ? "Permintaanmu disetujui petugas. Silakan ambil barangnya."
                                        : "Permintaanmu ditolak petugas.",
                                p[2].equals("SETUJU") ? Tema.SUKSES : Tema.BAHAYA);
                    }
                    // setiap ada kejadian, data dimuat ulang supaya tampilan sesuai
                    muatUlang();
                    break;
                default:
            }
        });
    }

    // panel di dalam JScrollPane yang lebarnya selalu mengikuti layar, jadi hanya
    // bisa digulir ke bawah
    private static class PanelIkutLebar extends JPanel implements javax.swing.Scrollable {
        PanelIkutLebar() {
            super(new BorderLayout());
        }

        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        // jarak gulir untuk satu putaran roda mouse
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) {
            return 16;
        }

        // jarak gulir saat mengklik area kosong di scrollbar
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) {
            return 200;
        }

        // true berarti lebar panel selalu disamakan dengan lebar area gulir
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        // false berarti tinggi panel mengikuti isinya, sehingga bisa digulir ke bawah
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    public static void main(String[] args) {
        Tema.pasang();
        String host = args.length > 0 ? args[0] : null;
        String lab = args.length > 1 ? args[1].toUpperCase() : null;
        // kalau IP server atau kode lab belum diberikan lewat argumen, keduanya diminta
        // lewat dialog
        if (host == null || lab == null || !Protokol.labValid(lab)) {
            Isian fHost = new Isian("Contoh: 192.168.1.10");
            fHost.setText(host == null ? "localhost" : host);
            Pilihan fLab = new Pilihan();
            for (String[] l : Protokol.LAB)
                fLab.addItem(l[1]);
            KotakDialog.Formulir isi = new KotakDialog.Formulir()
                    .kolom("IP server (laptop petugas)", fHost)
                    .kolom("Komputer ini ada di", fLab);
            if (!KotakDialog.formulir(null, "Pengaturan Komputer Lab",
                    "Diisi sekali saat komputer lab pertama kali dinyalakan.", Ikon.Jenis.KUNCI, isi, "Sambungkan",
                    () -> fHost.getText().isBlank() ? "IP server belum diisi" : null)) {
                return;
            }
            host = fHost.getText().trim();
            lab = Protokol.LAB[fLab.getSelectedIndex()][0];
        }
        // variabel di dalam lambda harus final, jadi nilainya disalin dulu
        String h = host, l = lab;
        // jendela dibuat di thread GUI sesuai aturan Swing
        SwingUtilities.invokeLater(() -> {
            AplikasiLab app = new AplikasiLab(h, l);
            try {
                // mulai mendengarkan siaran UDP di thread terpisah bernama Penerima-UDP
                Siaran.dengarkan(app::terimaSiaran, "Penerima-UDP");
            } catch (IOException e) {
                app.labelSiaran.setText("Gagal membuka siaran UDP: " + e.getMessage());
            }
            // posisi jendela diatur oleh sistem operasi, jadi beberapa AplikasiLab di satu
            // laptop tidak saling menumpuk
            app.setLocationByPlatform(true);
            app.setVisible(true);
            app.muatUlang();
        });
    }
}