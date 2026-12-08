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

/**
 * MODUL 4 (Sinkronisasi): "otak" LabSync yang dipakai bersama oleh semua thread
 * (thread web untuk setiap HP mahasiswa, thread TCP untuk petugas, dan thread
 * penjadwal).
 *
 * Race condition utama ada di peminjaman: CEK lalu AKSI.
 * if (barang.tersedia() <= 0) return HABIS; // 1. cek
 * barang.tambahDipinjam(); // 2. aksi
 * Tanpa kunci, dua mahasiswa bisa sama-sama lolos pengecekan untuk unit
 * terakhir.
 * Solusinya, seluruh langkah dibungkus synchronized (this).
 *
 * Semua method yang mengubah data juga synchronized, dan tidak ada method yang
 * mengambil kunci lain di dalamnya, jadi tidak mungkin deadlock.
 */
public class ManajerLab {

    private final boolean modeAman;
    private final Penyimpanan file;
    private final JamOperasional jam;
    private volatile String alasanTutup; // null = buka. Diisi kalau hari libur atau sudah ditutup petugas

    /**
     * Kode unik setiap kali server dinyalakan, dipakai aplikasi untuk mengenali
     * siaran UDP dari server ini.
     */
    private final String sesi = Long.toString(System.nanoTime() ^ System.currentTimeMillis(), 36).replace("-", "");

    private final Map<String, Barang> barang;
    private final Map<String, Peminjaman> pinjaman = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, Laporan> laporan = new LinkedHashMap<>();
    private final Map<String, String> blokir;
    private final AtomicInteger nomorPinjam = new AtomicInteger(0);
    private final AtomicInteger nomorLaporan = new AtomicInteger(0);

    public ManajerLab(Penyimpanan file, JamOperasional jam, String alasanTutup, boolean modeAman) throws IOException {
        this.file = file;
        this.jam = jam;
        this.alasanTutup = alasanTutup;
        this.modeAman = modeAman;
        this.barang = file.bacaInventaris();
        this.blokir = file.bacaBlokir();

        // Pulihkan data dari file supaya tidak hilang walaupun server sempat mati
        for (Peminjaman p : file.bacaPeminjaman()) {
            pinjaman.put(p.getId(), p);
            nomorPinjam.set(Math.max(nomorPinjam.get(), angka(p.getId())));
            Barang b = barang.get(p.getBarangId());
            if (b != null && p.masihAktif())
                b.tambahDipinjam();
        }
        for (Laporan l : file.bacaLaporan()) {
            laporan.put(l.getId(), l);
            nomorLaporan.set(Math.max(nomorLaporan.get(), angka(l.getId())));
            Barang b = barang.get(l.getBarangId());
            if (b != null && l.baru())
                b.tambahRusak();
        }
    }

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

    public String namaBarang(String barangId) {
        Barang b = barang.get(barangId);
        return b == null ? barangId : b.getNama();
    }

    // =====================================================================
    // MAHASISWA
    // =====================================================================

    /** @return OK|id|status|batas, HABIS|barangId, atau DITOLAK|alasan */
    public String pinjam(String nim, String nama, String lokasi, String barangId) {
        if (modeAman) {
            synchronized (this) {
                return pinjamInti(nim, nama, lokasi, barangId);
            }
        }
        return pinjamInti(nim, nama, lokasi, barangId); // tanpa kunci, khusus demo race condition
    }

    private String pinjamInti(String nim, String nama, String lokasi, String barangId) {
        Barang b = barang.get(barangId);
        if (b == null)
            return Protokol.gabung("DITOLAK", "Barang tidak ditemukan");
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
            return Protokol.gabung("DITOLAK",
                    "Akun diblokir: " + alasanBlokir.split(",")[0] + ". Hubungi petugas di prodi.");
        }
        if (jumlahAktifMilik(nim) >= Protokol.MAKS_PINJAM_PER_MAHASISWA) {
            return Protokol.gabung("DITOLAK",
                    "Maksimal " + Protokol.MAKS_PINJAM_PER_MAHASISWA + " barang per mahasiswa");
        }

        if (b.tersedia() <= 0)
            return Protokol.gabung("HABIS", barangId); // 1. CEK
        if (!modeAman)
            jeda(5); // celah untuk thread lain
        b.tambahDipinjam(); // 2. AKSI

        String id = String.format("PJ-%04d", nomorPinjam.incrementAndGet());
        boolean lintas = !b.getLab().equals(lokasi);
        String status = lintas ? "MENUNGGU" : "DIPINJAM";
        LocalDateTime batas = jam.batasKembali(b.getMaksJam());
        Peminjaman p = new Peminjaman(id, nim, nama, barangId, lokasi, LocalDateTime.now().withNano(0), batas, status,
                "");
        pinjaman.put(id, p);

        file.simpanPeminjaman(salinanPinjaman());
        file.catat(lintas ? "MINTA_LINTAS_LAB" : "PINJAM", id, nim, nama, barangId, "dipakai di " + lokasi);
        return Protokol.gabung("OK", id, status, batas.format(Peminjaman.JAM));
    }

    /** Mahasiswa mengembalikan sendiri sambil melaporkan kondisi barang. */
    public synchronized String kembalikan(String id, String nim, String kondisi, String catatan) {
        Peminjaman p = pinjaman.get(id);
        if (p == null || !p.getNim().equals(nim))
            return Protokol.gabung("DITOLAK", "Pinjaman tidak ditemukan");
        if (!p.getStatus().equals("DIPINJAM") && !p.getStatus().equals("TIDAK_KEMBALI")) {
            return Protokol.gabung("DITOLAK", "Status pinjaman " + p.getStatus() + ", tidak bisa dikembalikan");
        }
        Barang b = barang.get(p.getBarangId());
        b.kurangiDipinjam();
        p.setStatus("DIKEMBALIKAN");
        boolean rusak = "RUSAK".equalsIgnoreCase(kondisi);
        p.setCatatan((rusak ? "Dilaporkan rusak" : "Dilaporkan baik") + (catatan.isBlank() ? "" : ": " + catatan));
        if (rusak)
            buatLaporan(nim, p.getNama(), p.getBarangId(), "RUSAK", "Saat dikembalikan: " + catatan);

        file.simpanPeminjaman(salinanPinjaman());
        file.catat("KEMBALI", id, nim, p.getBarangId(), rusak ? "rusak" : "baik", catatan);
        return Protokol.gabung("OK", id,
                rusak ? "Dilaporkan rusak, menunggu pengecekan petugas" : "Menunggu pengecekan petugas");
    }

    /**
     * Laporan kerusakan barang lab (biasanya barang tetap: komputer, keyboard,
     * mouse).
     */
    public synchronized String lapor(String nim, String nama, String barangId, String keterangan) {
        if (!barang.containsKey(barangId))
            return Protokol.gabung("DITOLAK", "Barang tidak ditemukan");
        if (keterangan.isBlank())
            return Protokol.gabung("DITOLAK", "Jelaskan kerusakannya");
        Laporan l = buatLaporan(nim, nama, barangId, "RUSAK", keterangan);
        file.catat("LAPOR", l.getId(), nim, barangId, keterangan);
        return Protokol.gabung("OK", l.getId());
    }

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
    // PETUGAS
    // =====================================================================

    public synchronized String setujui(String id) {
        Peminjaman p = pinjaman.get(id);
        if (p == null || !p.getStatus().equals("MENUNGGU"))
            return Protokol.gabung("DITOLAK", "Permintaan tidak ditemukan");
        p.setStatus("DIPINJAM");
        p.setBatas(jam.batasKembali(barang.get(p.getBarangId()).getMaksJam()));
        file.simpanPeminjaman(salinanPinjaman());
        file.catat("SETUJUI", id, p.getNim(), p.getBarangId());
        return Protokol.gabung("OK", id);
    }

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

    /**
     * Hasil pengecekan petugas (lewat CCTV atau saat mengunci lab).
     * BAIK -> selesai. RUSAK / HILANG -> dibuat laporan dan mahasiswa diblokir.
     */
    public synchronized String verifikasi(String id, String hasil) {
        Peminjaman p = pinjaman.get(id);
        if (p == null)
            return Protokol.gabung("DITOLAK", "Pinjaman tidak ditemukan");
        String s = p.getStatus();
        if (!s.equals("DIKEMBALIKAN") && !s.equals("DIPINJAM") && !s.equals("TIDAK_KEMBALI")) {
            return Protokol.gabung("DITOLAK", "Pinjaman ini sudah selesai diproses");
        }
        Barang b = barang.get(p.getBarangId());
        boolean masihDiTangan = !s.equals("DIKEMBALIKAN");
        if (masihDiTangan)
            b.kurangiDipinjam();
        boolean sudahAdaLaporanRusak = p.getCatatan().startsWith("Dilaporkan rusak");

        switch (hasil) {
            case "BAIK":
                p.setStatus("SELESAI");
                if (sudahAdaLaporanRusak)
                    tutupLaporanTerakhir(p);
                p.setCatatan("Dicek petugas, kondisi baik");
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
                if (sudahAdaLaporanRusak)
                    tutupLaporanTerakhir(p);
                buatLaporan(p.getNim(), p.getNama(), p.getBarangId(), "HILANG",
                        "Tidak ditemukan saat dicek (" + id + ")");
                p.setCatatan("Dicek petugas, barang tidak ada");
                blokirMahasiswa(p.getNim(),
                        "Menghilangkan " + b.getNama() + " " + Protokol.namaLab(b.getLab()) + " (" + id + ")");
                break;
            default:
                if (masihDiTangan)
                    b.tambahDipinjam();
                return Protokol.gabung("DITOLAK", "Hasil harus BAIK, RUSAK, atau HILANG");
        }
        file.simpanPeminjaman(salinanPinjaman());
        file.catat("VERIFIKASI", id, p.getNim(), p.getBarangId(), hasil);
        return Protokol.gabung("OK", id, hasil);
    }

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

    public synchronized String bebaskan(String nim) {
        if (blokir.remove(nim) == null)
            return Protokol.gabung("DITOLAK", "NIM tidak sedang diblokir");
        file.simpanBlokir(blokir);
        file.catat("BEBASKAN", nim);
        return Protokol.gabung("OK", nim);
    }

    private void blokirMahasiswa(String nim, String alasan) {
        blokir.put(nim, Protokol.bersihkan(alasan) + "," + LocalDateTime.now().withNano(0));
        file.simpanBlokir(blokir);
    }

    private void bebaskanJikaTidakAdaMasalah(String nim) {
        for (Peminjaman p : salinanPinjaman()) {
            if (p.getNim().equals(nim) && (p.getStatus().equals("TIDAK_KEMBALI")
                    || p.getStatus().equals("RUSAK") || p.getStatus().equals("HILANG")))
                return;
        }
        if (blokir.remove(nim) != null)
            file.simpanBlokir(blokir);
    }

    /**
     * Dijalankan otomatis saat jam tutup (atau manual oleh petugas).
     * Permintaan lintas lab yang belum disetujui dibatalkan. Barang yang belum
     * kembali
     * ditandai TIDAK_KEMBALI dan peminjamnya diblokir. Laporan untuk petugas yang
     * mengunci lab ditulis ke file.
     * 
     * @return nama file laporan penutupan
     */
    public synchronized String prosesPenutupan() {
        if (alasanTutup == null)
            alasanTutup = Protokol.DITUTUP_PETUGAS; // setelah ini PINJAM ditolak
        int tidakKembali = 0;
        for (Peminjaman p : salinanPinjaman()) {
            if (p.getStatus().equals("MENUNGGU")) {
                p.setStatus("DITOLAK");
                p.setCatatan("Batal otomatis, lab tutup");
                barang.get(p.getBarangId()).kurangiDipinjam();
            } else if (p.getStatus().equals("DIPINJAM")) {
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

    private List<String> isiLaporanPenutupan() {
        List<String> isi = new ArrayList<>();
        isi.add("LAPORAN PENUTUPAN LAB - " + LocalDateTime.now().withNano(0).toString().replace('T', ' '));
        isi.add("Untuk petugas yang mengunci lab. Cocokkan dengan kondisi fisik di ruangan.");
        for (String[] lab : Protokol.LAB) {
            isi.add("");
            isi.add("=== " + lab[1] + " ===");
            List<String> belum = new ArrayList<>(), cek = new ArrayList<>(), rusak = new ArrayList<>();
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
    // DATA UNTUK DITAMPILKAN
    // =====================================================================

    public synchronized List<Barang> daftarBarang() {
        return new ArrayList<>(barang.values());
    }

    public synchronized String teksBarang() {
        StringBuilder sb = new StringBuilder("BARANG");
        for (Barang b : barang.values())
            sb.append('|').append(b.keTeks());
        return sb.toString();
    }

    public synchronized String teksStok() {
        StringBuilder sb = new StringBuilder("STOK");
        for (Barang b : barang.values()) {
            sb.append('|').append(b.getId()).append(',').append(b.tersedia()).append(',').append(b.getJumlah());
        }
        return sb.toString();
    }

    /**
     * Membuka lagi lab yang tadi ditutup petugas (misalnya setelah demo penutupan,
     * atau salah tekan).
     * Data penutupan (barang tidak kembali, blokir) tidak dibatalkan. Kalau perlu,
     * cabut blokir lewat menu Blokir.
     * Lab yang tutup karena hari libur atau sudah lewat jam operasional tetap tidak
     * bisa dibuka.
     */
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

    public String teksStatus() {
        return Protokol.gabung("STATUS", jam.sedangBuka() && alasanTutup == null ? 1 : 0, jam.menitMenujuTutup(),
                jam.getBuka().format(Peminjaman.JAM), jam.getTutup().format(Peminjaman.JAM),
                alasanTutup == null ? "-" : Protokol.bersihkan(alasanTutup), sesi);
    }

    public List<Peminjaman> daftarPinjaman(Predicate<Peminjaman> syarat) {
        List<Peminjaman> hasil = new ArrayList<>();
        for (Peminjaman p : salinanPinjaman())
            if (syarat.test(p))
                hasil.add(p);
        return hasil;
    }

    public String teksPinjaman(Predicate<Peminjaman> syarat) {
        StringBuilder sb = new StringBuilder("DATA");
        for (Peminjaman p : daftarPinjaman(syarat))
            sb.append('|').append(p.keTeks(namaBarang(p.getBarangId())));
        return sb.toString();
    }

    public synchronized List<Laporan> daftarLaporan() {
        return new ArrayList<>(laporan.values());
    }

    public synchronized String teksLaporan() {
        StringBuilder sb = new StringBuilder("DATA");
        List<Laporan> daftar = new ArrayList<>(laporan.values());
        Collections.reverse(daftar);
        for (Laporan l : daftar)
            sb.append('|').append(l.keTeks(namaBarang(l.getBarangId())));
        return sb.toString();
    }

    public synchronized String teksBlokir() {
        StringBuilder sb = new StringBuilder("DATA");
        for (Map.Entry<String, String> e : blokir.entrySet())
            sb.append('|').append(e.getKey()).append(',').append(e.getValue());
        return sb.toString();
    }

    public synchronized String alasanBlokir(String nim) {
        String a = blokir.get(nim);
        return a == null ? null : a.split(",")[0];
    }

    public List<Peminjaman> salinanPinjaman() {
        synchronized (pinjaman) { // wajib saat iterasi synchronizedMap
            return new ArrayList<>(pinjaman.values());
        }
    }

    public Peminjaman cari(String id) {
        return pinjaman.get(id);
    }

    private int jumlahAktifMilik(String nim) {
        int n = 0;
        for (Peminjaman p : salinanPinjaman())
            if (p.getNim().equals(nim) && p.masihAktif())
                n++;
        return n;
    }

    private static void jeda(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}