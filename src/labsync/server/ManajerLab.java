package labsync.server;

import labsync.jaringan.Protokol;
import labsync.model.Barang;
import labsync.model.Peminjaman;
import labsync.model.Laporan;
import labsync.data.Penyimpanan;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

// modul 4 (sinkronisasi), kelas ini menyimpan seluruh data dan aturan peminjaman LabSync
// hanya ada satu objek ManajerLab di server, dan objek itu dipakai bersama oleh semua thread,
// yaitu thread HandlerKlien (satu per aplikasi yang tersambung) dan thread penjadwal
//
// bagian yang rawan race condition ada di peminjaman, karena polanya cek dulu baru ubah:
//   if (b.tersedia() <= 0) return HABIS;   // langkah 1, cek stok
//   b.tambahDipinjam();                    // langkah 2, kurangi stok
// kalau dua thread masuk hampir bersamaan, keduanya bisa lolos langkah 1 sebelum salah satu
// sempat menjalankan langkah 2, akibatnya satu unit terakhir dipinjam dua orang
// karena itu kedua langkah dibungkus synchronized (this) supaya hanya satu thread yang bisa masuk
//
// method lain yang mengubah data juga synchronized pada objek yang sama
// di dalamnya kadang ada kunci kedua, yaitu kunci map pinjaman saat menyalin isinya (salinanPinjaman),
// tetapi urutannya selalu sama: kunci this dulu, baru kunci pinjaman
// tidak ada kode yang memegang kunci pinjaman lalu meminta kunci this, jadi deadlock tidak mungkin terjadi
public class ManajerLab {

    // false kalau server dijalankan dengan argumen tidak-aman (khusus demo race
    // condition)
    private final boolean modeAman;
    private final Penyimpanan file;
    private final JamOperasional jam;
    // null berarti lab buka, terisi saat hari libur atau ditutup petugas
    // volatile supaya perubahan dari satu thread langsung terlihat oleh thread lain
    private volatile String alasanTutup;

    // kode acak yang dibuat setiap server dinyalakan
    // dipakai aplikasi untuk mengenali siaran UDP dari server ini, bukan dari
    // server LabSync lain di WiFi yang sama
    private final String sesi = Long.toString(System.nanoTime() ^ System.currentTimeMillis(), 36).replace("-", "");

    // semua data disimpan di map dengan id sebagai kunci, LinkedHashMap dipakai
    // supaya urutannya tetap
    private final Map<String, Barang> barang;
    // map pinjaman dibungkus synchronizedMap karena juga dibaca dari luar method
    // synchronized, misalnya oleh penjadwal
    private final Map<String, Peminjaman> pinjaman = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Laporan> laporan = new LinkedHashMap<>();
    // isi map blokir: nim sebagai kunci, nilainya alasan dan waktu blokir yang
    // dipisah koma
    private final Map<String, String> blokir;
    // penghitung untuk membuat id baru seperti PJ-0001 dan LP-001
    // AtomicInteger dipakai supaya penambahan angkanya tetap aman walaupun
    // dipanggil dari banyak thread
    private final AtomicInteger nomorPinjam = new AtomicInteger(0);
    private final AtomicInteger nomorLaporan = new AtomicInteger(0);

    public ManajerLab(Penyimpanan file, JamOperasional jam, String alasanTutup, boolean modeAman) throws IOException {
        this.file = file;
        this.jam = jam;
        this.alasanTutup = alasanTutup;
        this.modeAman = modeAman;
        this.barang = file.bacaInventaris();
        this.blokir = file.bacaBlokir();

        // data peminjaman dibaca ulang dari file, jadi tetap ada walaupun server sempat
        // mati
        for (Peminjaman p : file.bacaPeminjaman()) {
            pinjaman.put(p.getId(), p);
            // penghitung id dilanjutkan dari id terbesar yang ada di file supaya tidak ada
            // id kembar
            nomorPinjam.set(Math.max(nomorPinjam.get(), angka(p.getId())));
            // stok barang dihitung ulang dari pinjaman yang masih aktif
            Barang b = barang.get(p.getBarangId());
            if (b != null && p.masihAktif())
                b.tambahDipinjam();
        }
        // laporan juga dipulihkan, unit yang laporannya belum selesai dianggap tidak
        // bisa dipakai
        for (Laporan l : file.bacaLaporan()) {
            laporan.put(l.getId(), l);
            nomorLaporan.set(Math.max(nomorLaporan.get(), angka(l.getId())));
            Barang b = barang.get(l.getBarangId());
            if (b != null && l.baru())
                b.tambahRusak();
        }
    }

    // mengambil angka dari id, misalnya PJ-0012 menjadi 12
    private static int angka(String id) {
        return Integer.parseInt(id.substring(id.indexOf('-') + 1));
    }

    public JamOperasional getJam() {
        return jam;
    }

    public String getAlasanTutup() {
        return alasanTutup;
    }

    public String getSesi() {
        return sesi;
    }

    public int jumlahBarang() {
        return barang.size();
    }

    public int jumlahPinjamanAktif() {
        return daftarPinjaman(Peminjaman::masihAktif).size();
    }

    // nama barang berdasarkan id, kalau id tidak ditemukan yang dikembalikan id itu
    // sendiri
    public String namaBarang(String barangId) {
        Barang b = barang.get(barangId);
        return b == null ? barangId : b.getNama();
    }

    // =====================================================================
    // aksi mahasiswa
    // =====================================================================

    // mahasiswa meminjam barang
    // balasannya OK|id|status|batas kalau berhasil, HABIS|barangId kalau stok
    // habis, atau DITOLAK|alasan
    public String pinjam(String nim, String nama, String lokasi, String barangId) {
        if (modeAman) {
            // mode normal, seluruh proses pinjam dikunci supaya hanya satu thread yang bisa
            // masuk
            synchronized (this) {
                return pinjamInti(nim, nama, lokasi, barangId);
            }
        }
        // mode tidak-aman, tanpa kunci, hanya untuk demo race condition
        return pinjamInti(nim, nama, lokasi, barangId);
    }

    // isi proses pinjam, dipisah dari pinjam() supaya bisa dijalankan dengan atau
    // tanpa kunci
    private String pinjamInti(String nim, String nama, String lokasi, String barangId) {
        // pengecekan aturan satu per satu, kalau ada yang tidak terpenuhi langsung
        // ditolak
        Barang b = barang.get(barangId);
        if (b == null)
            return Protokol.gabung("DITOLAK", "Barang tidak ditemukan");
        // komputer, keyboard, dan mouse tidak boleh dipinjam
        if (!b.bisaDipinjam())
            return Protokol.gabung("DITOLAK", b.getNama() + " tidak boleh dibawa keluar dari lab");
        if (alasanTutup != null)
            return Protokol.gabung("DITOLAK", "Lab tutup: " + alasanTutup);
        if (!jam.sedangBuka())
            return Protokol.gabung("DITOLAK", "Lab hanya buka pukul " + jam.teks());
        if (!Protokol.labValid(lokasi))
            return Protokol.gabung("DITOLAK", "Lokasi lab tidak valid");
        String alasanBlokir = blokir.get(nim);
        if (alasanBlokir != null) {
            // yang ditampilkan hanya alasannya, bagian waktu setelah koma tidak ikut
            return Protokol.gabung("DITOLAK",
                    "Akun diblokir: " + alasanBlokir.split(",")[0] + ". Hubungi petugas di prodi.");
        }
        if (jumlahAktifMilik(nim) >= Protokol.MAKS_PINJAM_PER_MAHASISWA) {
            return Protokol.gabung("DITOLAK",
                    "Maksimal " + Protokol.MAKS_PINJAM_PER_MAHASISWA + " barang per mahasiswa");
        }

        // bagian rawan race condition
        if (b.tersedia() <= 0)
            return Protokol.gabung("HABIS", barangId); // langkah 1, cek stok
        // jeda 5 ms hanya di mode tidak-aman
        // di server sungguhan jarak antara cek dan ubah juga ada (penjadwalan thread,
        // akses file),
        // hanya saja sangat singkat sehingga bentrokan jarang terlihat
        // jeda ini memperlebar celah itu supaya race condition pasti muncul saat demo
        if (!modeAman)
            jeda(5);
        b.tambahDipinjam(); // langkah 2, kurangi stok

        String id = String.format("PJ-%04d", nomorPinjam.incrementAndGet());
        // pinjam dari lab lain harus menunggu persetujuan petugas dulu
        boolean lintas = !b.getLab().equals(lokasi);
        String status = lintas ? "MENUNGGU" : "DIPINJAM";
        LocalDateTime batas = jam.batasKembali(b.getMaksJam());
        Peminjaman p = new Peminjaman(id, nim, nama, barangId, lokasi, LocalDateTime.now().withNano(0), batas, status,
                "");
        pinjaman.put(id, p);

        // data langsung disimpan ke file dan dicatat di riwayat
        file.simpanPeminjaman(salinanPinjaman());
        file.catat(lintas ? "MINTA_LINTAS_LAB" : "PINJAM", id, nim, nama, barangId, "dipakai di " + lokasi);
        return Protokol.gabung("OK", id, status, batas.format(Peminjaman.JAM));
    }

    // mahasiswa mengembalikan barang sendiri sambil memilih kondisinya
    // statusnya belum selesai, masih menunggu dicek petugas lewat CCTV atau saat
    // mengunci lab
    public synchronized String kembalikan(String id, String nim, String kondisi, String catatan) {
        Peminjaman p = pinjaman.get(id);
        // nim dicocokkan supaya mahasiswa tidak bisa mengembalikan pinjaman orang lain
        if (p == null || !p.getNim().equals(nim))
            return Protokol.gabung("DITOLAK", "Pinjaman tidak ditemukan");
        // yang boleh dikembalikan hanya barang yang sedang dipinjam atau yang terlambat
        // sampai lab tutup
        if (!p.getStatus().equals("DIPINJAM") && !p.getStatus().equals("TIDAK_KEMBALI")) {
            return Protokol.gabung("DITOLAK", "Status pinjaman " + p.getStatus() + ", tidak bisa dikembalikan");
        }
        Barang b = barang.get(p.getBarangId());
        b.kurangiDipinjam();
        p.setStatus("DIKEMBALIKAN");
        boolean rusak = "RUSAK".equalsIgnoreCase(kondisi);
        p.setCatatan((rusak ? "Dilaporkan rusak" : "Dilaporkan baik") + (catatan.isBlank() ? "" : ": " + catatan));
        // kalau mahasiswa melaporkan rusak, langsung dibuatkan laporan kerusakan
        if (rusak)
            buatLaporan(nim, p.getNama(), p.getBarangId(), "RUSAK", "Saat dikembalikan: " + catatan);

        file.simpanPeminjaman(salinanPinjaman());
        file.catat("KEMBALI", id, nim, p.getBarangId(), rusak ? "rusak" : "baik", catatan);
        return Protokol.gabung("OK", id,
                rusak ? "Dilaporkan rusak, menunggu pengecekan petugas" : "Menunggu pengecekan petugas");
    }

    // laporan kerusakan dari mahasiswa, biasanya untuk barang tetap seperti
    // komputer, keyboard, dan mouse
    public synchronized String lapor(String nim, String nama, String barangId, String keterangan) {
        if (!barang.containsKey(barangId))
            return Protokol.gabung("DITOLAK", "Barang tidak ditemukan");
        if (keterangan.isBlank())
            return Protokol.gabung("DITOLAK", "Jelaskan kerusakannya");
        Laporan l = buatLaporan(nim, nama, barangId, "RUSAK", keterangan);
        file.catat("LAPOR", l.getId(), nim, barangId, keterangan);
        return Protokol.gabung("OK", l.getId());
    }

    // membuat laporan baru dan menandai satu unit barang tidak bisa dipakai
    // tidak synchronized sendiri karena hanya dipanggil dari method yang sudah
    // synchronized
    private Laporan buatLaporan(String nim, String nama, String barangId, String jenis, String keterangan) {
        String id = String.format("LP-%03d", nomorLaporan.incrementAndGet());
        Laporan l = new Laporan(id, nim, nama, barangId, jenis, Protokol.bersihkan(keterangan),
                LocalDateTime.now().withNano(0), "BARU");
        laporan.put(id, l);
        barang.get(barangId).tambahRusak();
        file.simpanLaporan(laporan.values());
        return l;
    }

    // =====================================================================
    // aksi petugas
    // =====================================================================

    // menyetujui pinjam lintas lab
    public synchronized String setujui(String id) {
        Peminjaman p = pinjaman.get(id);
        if (p == null || !p.getStatus().equals("MENUNGGU"))
            return Protokol.gabung("DITOLAK", "Permintaan tidak ditemukan");
        p.setStatus("DIPINJAM");
        // batas kembali dihitung ulang dari saat disetujui, bukan dari saat meminta
        p.setBatas(jam.batasKembali(barang.get(p.getBarangId()).getMaksJam()));
        file.simpanPeminjaman(salinanPinjaman());
        file.catat("SETUJUI", id, p.getNim(), p.getBarangId());
        return Protokol.gabung("OK", id);
    }

    // menolak pinjam lintas lab, stok yang tadinya ditahan dikembalikan
    public synchronized String tolak(String id) {
        Peminjaman p = pinjaman.get(id);
        if (p == null || !p.getStatus().equals("MENUNGGU"))
            return Protokol.gabung("DITOLAK", "Permintaan tidak ditemukan");
        p.setStatus("DITOLAK");
        p.setCatatan("Ditolak petugas");
        barang.get(p.getBarangId()).kurangiDipinjam();
        file.simpanPeminjaman(salinanPinjaman());
        file.catat("TOLAK", id, p.getNim(), p.getBarangId());
        return Protokol.gabung("OK", id);
    }

    // hasil pengecekan petugas lewat CCTV atau saat mengunci lab
    // BAIK membuat pinjaman selesai, RUSAK atau HILANG membuat laporan baru dan
    // peminjamnya diblokir
    public synchronized String verifikasi(String id, String hasil) {
        Peminjaman p = pinjaman.get(id);
        if (p == null)
            return Protokol.gabung("DITOLAK", "Pinjaman tidak ditemukan");
        String s = p.getStatus();
        if (!s.equals("DIKEMBALIKAN") && !s.equals("DIPINJAM") && !s.equals("TIDAK_KEMBALI")) {
            return Protokol.gabung("DITOLAK", "Pinjaman ini sudah selesai diproses");
        }
        Barang b = barang.get(p.getBarangId());
        // kalau mahasiswa belum menekan Kembalikan tapi petugas sudah mengecek, stoknya
        // dikembalikan di sini
        boolean masihDiTangan = !s.equals("DIKEMBALIKAN");
        if (masihDiTangan)
            b.kurangiDipinjam();
        // penanda apakah mahasiswa sudah melaporkan rusak saat mengembalikan, supaya
        // laporan tidak dibuat dua kali
        boolean sudahAdaLaporanRusak = p.getCatatan().startsWith("Dilaporkan rusak");

        switch (hasil) {
            case "BAIK":
                p.setStatus("SELESAI");
                // mahasiswa bilang rusak tapi ternyata baik, laporannya ditutup
                if (sudahAdaLaporanRusak)
                    tutupLaporanTerakhir(p);
                p.setCatatan("Dicek petugas, kondisi baik");
                // barang yang tadinya tidak kembali ternyata ada, blokirnya dicabut kalau tidak
                // ada masalah lain
                if (s.equals("TIDAK_KEMBALI"))
                    bebaskanJikaTidakAdaMasalah(p.getNim());
                break;
            case "RUSAK":
                p.setStatus("RUSAK");
                if (!sudahAdaLaporanRusak)
                    buatLaporan(p.getNim(), p.getNama(), p.getBarangId(), "RUSAK",
                            "Ditemukan rusak oleh petugas (" + id + ")");
                p.setCatatan("Dicek petugas, barang rusak");
                blokirMahasiswa(p.getNim(),
                        "Merusak " + b.getNama() + " " + Protokol.namaLab(b.getLab()) + " (" + id + ")");
                break;
            case "HILANG":
                p.setStatus("HILANG");
                // laporan rusak dari mahasiswa diganti dengan laporan hilang
                if (sudahAdaLaporanRusak)
                    tutupLaporanTerakhir(p);
                buatLaporan(p.getNim(), p.getNama(), p.getBarangId(), "HILANG",
                        "Tidak ditemukan saat dicek (" + id + ")");
                p.setCatatan("Dicek petugas, barang tidak ada");
                blokirMahasiswa(p.getNim(),
                        "Menghilangkan " + b.getNama() + " " + Protokol.namaLab(b.getLab()) + " (" + id + ")");
                break;
            default:
                // hasil tidak dikenal, stok yang tadi dikurangi dikembalikan seperti semula
                if (masihDiTangan)
                    b.tambahDipinjam();
                return Protokol.gabung("DITOLAK", "Hasil harus BAIK, RUSAK, atau HILANG");
        }
        file.simpanPeminjaman(salinanPinjaman());
        file.catat("VERIFIKASI", id, p.getNim(), p.getBarangId(), hasil);
        return Protokol.gabung("OK", id, hasil);
    }

    // menutup laporan yang masih baru untuk barang dan mahasiswa yang sama
    private void tutupLaporanTerakhir(Peminjaman p) {
        for (Laporan l : laporan.values()) {
            if (l.baru() && l.getBarangId().equals(p.getBarangId()) && l.getNim().equals(p.getNim())) {
                l.setStatus("SELESAI");
                barang.get(l.getBarangId()).kurangiRusak();
                file.simpanLaporan(laporan.values());
                return;
            }
        }
    }

    // petugas menandai laporan selesai karena barang sudah diperbaiki atau diganti
    public synchronized String perbaiki(String idLaporan) {
        Laporan l = laporan.get(idLaporan);
        if (l == null || !l.baru())
            return Protokol.gabung("DITOLAK", "Laporan tidak ditemukan");
        l.setStatus("SELESAI");
        barang.get(l.getBarangId()).kurangiRusak();
        file.simpanLaporan(laporan.values());
        file.catat("PERBAIKI", idLaporan, l.getBarangId());
        return Protokol.gabung("OK", idLaporan);
    }

    // petugas mencabut blokir mahasiswa
    public synchronized String bebaskan(String nim) {
        // remove() bernilai null kalau nim memang tidak ada di daftar blokir
        if (blokir.remove(nim) == null)
            return Protokol.gabung("DITOLAK", "NIM tidak sedang diblokir");
        file.simpanBlokir(blokir);
        file.catat("BEBASKAN", nim);
        return Protokol.gabung("OK", nim);
    }

    // memblokir mahasiswa, alasan dan waktunya disimpan dengan pemisah koma
    private void blokirMahasiswa(String nim, String alasan) {
        blokir.put(nim, Protokol.bersihkan(alasan) + "," + LocalDateTime.now().withNano(0));
        file.simpanBlokir(blokir);
    }

    // mencabut blokir hanya kalau mahasiswa itu tidak punya pinjaman bermasalah
    // lain
    private void bebaskanJikaTidakAdaMasalah(String nim) {
        for (Peminjaman p : salinanPinjaman()) {
            if (p.getNim().equals(nim) && (p.getStatus().equals("TIDAK_KEMBALI")
                    || p.getStatus().equals("RUSAK") || p.getStatus().equals("HILANG")))
                return;
        }
        if (blokir.remove(nim) != null)
            file.simpanBlokir(blokir);
    }

    // proses penutupan lab, berjalan otomatis saat jam tutup atau ditekan manual
    // oleh petugas
    // permintaan lintas lab yang belum disetujui dibatalkan, barang yang belum
    // kembali ditandai TIDAK_KEMBALI,
    // peminjamnya diblokir, lalu ringkasannya ditulis ke file untuk petugas yang
    // mengunci lab
    // hasilnya adalah nama file laporan penutupan
    public synchronized String prosesPenutupan() {
        if (alasanTutup == null)
            alasanTutup = Protokol.DITUTUP_PETUGAS; // mulai dari sini semua PINJAM ditolak
        int tidakKembali = 0;
        for (Peminjaman p : salinanPinjaman()) {
            if (p.getStatus().equals("MENUNGGU")) {
                // permintaan lintas lab yang belum disetujui dibatalkan dan stoknya
                // dikembalikan
                p.setStatus("DITOLAK");
                p.setCatatan("Batal otomatis, lab tutup");
                barang.get(p.getBarangId()).kurangiDipinjam();
            } else if (p.getStatus().equals("DIPINJAM")) {
                // barang yang belum kembali saat lab tutup, peminjamnya langsung diblokir
                p.setStatus("TIDAK_KEMBALI");
                p.setCatatan("Belum dikembalikan saat lab tutup");
                Barang b = barang.get(p.getBarangId());
                blokirMahasiswa(p.getNim(), "Tidak mengembalikan " + b.getNama() + " " + Protokol.namaLab(b.getLab())
                        + " sebelum lab tutup (" + p.getId() + ")");
                tidakKembali++;
            }
        }
        file.simpanPeminjaman(salinanPinjaman());
        file.catat("PENUTUPAN", tidakKembali + " barang belum kembali");
        return file.tulisPenutupan(isiLaporanPenutupan());
    }

    // menyusun isi file laporan penutupan, dikelompokkan per lab
    // setiap lab berisi barang yang belum kembali, barang yang perlu dicek fisik,
    // dan barang rusak atau hilang
    private List<String> isiLaporanPenutupan() {
        List<String> isi = new ArrayList<>();
        isi.add("LAPORAN PENUTUPAN LAB - " + LocalDateTime.now().withNano(0).toString().replace('T', ' '));
        isi.add("Untuk petugas yang mengunci lab. Cocokkan dengan kondisi fisik di ruangan.");
        for (String[] lab : Protokol.LAB) {
            isi.add("");
            isi.add("=== " + lab[1] + " ===");
            List<String> belum = new ArrayList<>(), cek = new ArrayList<>(), rusak = new ArrayList<>();
            // pinjaman dikelompokkan berdasarkan lab asal barangnya
            for (Peminjaman p : salinanPinjaman()) {
                if (!p.getLabAsal().equals(lab[0]))
                    continue;
                String baris = "  - " + namaBarang(p.getBarangId()) + " | " + p.getNama() + " (" + p.getNim() + ") | "
                        + p.getId();
                if (p.getStatus().equals("TIDAK_KEMBALI"))
                    belum.add(baris + " | dipakai di " + Protokol.namaLab(p.getLokasi()));
                if (p.getStatus().equals("DIKEMBALIKAN"))
                    cek.add(baris + " | " + p.getCatatan());
            }
            // laporan yang belum selesai untuk barang di lab ini, dikenali dari awalan id
            // barang, misalnya L1-
            for (Laporan l : laporan.values()) {
                if (l.baru() && l.getBarangId().startsWith(lab[0] + "-")) {
                    rusak.add("  - " + namaBarang(l.getBarangId()) + " | " + l.getJenis() + " | " + l.getKeterangan());
                }
            }
            isi.add("Belum dikembalikan (" + belum.size() + "):");
            isi.addAll(belum.isEmpty() ? List.of("  (tidak ada)") : belum);
            isi.add("Sudah dikembalikan, perlu dicek fisik (" + cek.size() + "):");
            isi.addAll(cek.isEmpty() ? List.of("  (tidak ada)") : cek);
            isi.add("Rusak / hilang, belum ditangani (" + rusak.size() + "):");
            isi.addAll(rusak.isEmpty() ? List.of("  (tidak ada)") : rusak);
        }
        return isi;
    }

    // =====================================================================
    // data untuk ditampilkan di aplikasi
    // =====================================================================

    // salinan daftar barang, yang dikembalikan salinan supaya map aslinya tidak
    // bisa diubah dari luar
    public synchronized List<Barang> daftarBarang() {
        return new ArrayList<>(barang.values());
    }

    // daftar barang lengkap dalam format pesan, dipakai untuk balasan perintah
    // DAFTAR
    public synchronized String teksBarang() {
        StringBuilder sb = new StringBuilder("BARANG");
        for (Barang b : barang.values())
            sb.append('|').append(b.keTeks());
        return sb.toString();
    }

    // stok terbaru setiap barang dalam format STOK|id,tersedia,jumlah|..., dipakai
    // untuk siaran UDP
    public synchronized String teksStok() {
        StringBuilder sb = new StringBuilder("STOK");
        for (Barang b : barang.values()) {
            sb.append('|').append(b.getId()).append(',').append(b.tersedia()).append(',').append(b.getJumlah());
        }
        return sb.toString();
    }

    // membuka lagi lab yang sebelumnya ditutup petugas, misalnya setelah demo
    // penutupan atau karena salah tekan
    // hasil penutupan (barang tidak kembali dan blokir) tetap berlaku, blokir bisa
    // dicabut lewat menu Blokir
    // lab yang tutup karena hari libur atau di luar jam operasional tidak bisa
    // dibuka dengan cara ini
    public synchronized String bukaKembali() {
        if (alasanTutup == null)
            return Protokol.gabung("DITOLAK", "Lab memang sedang buka");
        if (!alasanTutup.equals(Protokol.DITUTUP_PETUGAS)) {
            return Protokol.gabung("DITOLAK", "Lab tutup karena " + alasanTutup + ", tidak bisa dibuka dari dashboard");
        }
        if (!jam.sedangBuka()) {
            return Protokol.gabung("DITOLAK", "Sudah di luar jam operasional (" + jam.teks() + ")");
        }
        alasanTutup = null;
        return Protokol.gabung("OK", "Lab dibuka lagi");
    }

    // status lab dalam format
    // STATUS|buka|menitMenujuTutup|jamBuka|jamTutup|alasanTutup|sesi
    // tidak synchronized karena hanya membaca nilai, dan alasanTutup sudah volatile
    public String teksStatus() {
        return Protokol.gabung("STATUS", jam.sedangBuka() && alasanTutup == null ? 1 : 0, jam.menitMenujuTutup(),
                jam.getBuka().format(Peminjaman.JAM), jam.getTutup().format(Peminjaman.JAM),
                alasanTutup == null ? "-" : Protokol.bersihkan(alasanTutup), sesi);
    }

    // daftar pinjaman yang memenuhi syarat tertentu, syaratnya dikirim sebagai
    // Predicate
    public List<Peminjaman> daftarPinjaman(Predicate<Peminjaman> syarat) {
        List<Peminjaman> hasil = new ArrayList<>();
        for (Peminjaman p : salinanPinjaman())
            if (syarat.test(p))
                hasil.add(p);
        return hasil;
    }

    // daftar pinjaman dalam format pesan DATA|baris|baris|...
    public String teksPinjaman(Predicate<Peminjaman> syarat) {
        StringBuilder sb = new StringBuilder("DATA");
        for (Peminjaman p : daftarPinjaman(syarat))
            sb.append('|').append(p.keTeks(namaBarang(p.getBarangId())));
        return sb.toString();
    }

    public synchronized List<Laporan> daftarLaporan() {
        return new ArrayList<>(laporan.values());
    }

    // daftar laporan dalam format pesan, urutannya dibalik supaya laporan terbaru
    // tampil paling atas
    public synchronized String teksLaporan() {
        StringBuilder sb = new StringBuilder("DATA");
        List<Laporan> daftar = new ArrayList<>(laporan.values());
        Collections.reverse(daftar);
        for (Laporan l : daftar)
            sb.append('|').append(l.keTeks(namaBarang(l.getBarangId())));
        return sb.toString();
    }

    // daftar mahasiswa yang diblokir dalam format DATA|nim,alasan,waktu|...
    public synchronized String teksBlokir() {
        StringBuilder sb = new StringBuilder("DATA");
        for (Map.Entry<String, String> e : blokir.entrySet())
            sb.append('|').append(e.getKey()).append(',').append(e.getValue());
        return sb.toString();
    }

    // alasan blokir seorang mahasiswa tanpa bagian waktunya, hasilnya null kalau
    // tidak diblokir
    public synchronized String alasanBlokir(String nim) {
        String a = blokir.get(nim);
        return a == null ? null : a.split(",")[0];
    }

    // salinan semua pinjaman supaya bisa dibaca tanpa bentrok dengan thread lain
    // yang sedang mengubah map
    public List<Peminjaman> salinanPinjaman() {
        // walaupun map-nya synchronizedMap, saat menyalin isinya tetap harus dikunci
        // manual
        synchronized (pinjaman) {
            return new ArrayList<>(pinjaman.values());
        }
    }

    public Peminjaman cari(String id) {
        return pinjaman.get(id);
    }

    // menghitung berapa barang yang masih dipegang seorang mahasiswa, dipakai untuk
    // aturan maksimal 2 barang
    private int jumlahAktifMilik(String nim) {
        int n = 0;
        for (Peminjaman p : salinanPinjaman())
            if (p.getNim().equals(nim) && p.masihAktif())
                n++;
        return n;
    }

    // menghentikan thread sebentar, hanya dipakai di mode tidak-aman untuk demo
    // race condition
    private static void jeda(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}