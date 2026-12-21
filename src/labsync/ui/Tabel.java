package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Set;

// tabel dengan tampilan yang lebih bersih dari JTable bawaan
// tanpa garis vertikal, barisnya lebih tinggi, ada efek hover, dan kolom status tampil sebagai Lencana berwarna
public class Tabel extends JTable {

    // nama-nama kolom yang isinya ditampilkan sebagai Lencana, misalnya kolom
    // Status
    private final Set<String> kolomStatus;
    // nomor baris yang sedang dilewati mouse, -1 berarti tidak ada
    private int barisHover = -1;

    public Tabel(String[] kolom, Set<String> kolomStatus) {
        // semua sel dibuat tidak bisa diedit karena tabel ini hanya untuk menampilkan
        // data dari server
        super(new DefaultTableModel(kolom, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        });
        this.kolomStatus = kolomStatus;
        setRowHeight(46);
        // garis kotak antarsel dihilangkan, pemisah baris digambar sendiri di renderer
        setShowGrid(false);
        setIntercellSpacing(new Dimension(0, 0));
        // hanya satu baris yang bisa dipilih dalam satu waktu
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        // tabel tetap memenuhi area gulir walaupun barisnya masih sedikit
        setFillsViewportHeight(true);
        setBackground(Tema.PERMUKAAN);
        // urutan kolom tidak boleh digeser dengan cara menyeret judul kolom
        getTableHeader().setReorderingAllowed(false);
        getTableHeader().setPreferredSize(new Dimension(0, 38));
        getTableHeader().setDefaultRenderer(new PenggambarKepala());
        setDefaultRenderer(Object.class, new PenggambarSel());

        // mencatat baris yang sedang dilewati mouse, repaint hanya dilakukan kalau
        // barisnya berganti
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int r = rowAtPoint(e.getPoint());
                if (r != barisHover) {
                    barisHover = r;
                    repaint();
                }
            }
        });
        // efek hover dihapus saat mouse keluar dari tabel
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                barisHover = -1;
                repaint();
            }
        });
    }

    // memberikan model tabel supaya aplikasi bisa menambah atau menghapus baris
    public DefaultTableModel data() {
        return (DefaultTableModel) getModel();
    }

    // mengatur lebar kolom secara berurutan, misalnya lebar(80, 200, 120)
    public void lebar(int... px) {
        for (int i = 0; i < px.length && i < getColumnCount(); i++)
            getColumnModel().getColumn(i).setPreferredWidth(px[i]);
    }

    // mengambil isi kolom tertentu dari baris yang sedang dipilih, hasilnya null
    // kalau belum ada baris yang dipilih
    public String nilaiTerpilih(int kolom) {
        int r = getSelectedRow();
        return r < 0 ? null : String.valueOf(getValueAt(r, kolom));
    }

    // membungkus tabel ke dalam JScrollPane dengan latar putih dan judul kolom yang
    // tetap di atas saat digulir
    public JScrollPane gulir() {
        JScrollPane sp = Tema.gulir(this);
        sp.getViewport().setOpaque(true);
        sp.getViewport().setBackground(Tema.PERMUKAAN);
        sp.setColumnHeaderView(getTableHeader());
        return sp;
    }

    // mengecek apakah baris perlu diberi latar kemerahan
    // baris dianggap bermasalah kalau warna statusnya merah, misalnya terlambat
    // atau hilang
    private boolean barisMerah(int r) {
        if (!kolomStatus.contains("Status"))
            return false;
        int c = getColumnModel().getColumnIndex("Status");
        return Tema.warnaStatus(String.valueOf(getValueAt(r, c))) == Tema.BAHAYA;
    }

    // pengatur tampilan judul kolom: huruf kapital kecil, tebal, dan berlatar abu
    // muda
    private class PenggambarKepala extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, r, c);
            l.setText(String.valueOf(v).toUpperCase());
            l.setFont(Tema.huruf(Font.BOLD, 11));
            l.setForeground(Tema.TEKS_2);
            l.setBackground(Tema.LATAR);
            // garis tipis di atas dan bawah judul kolom, ditambah jarak teks dari kiri
            l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, Tema.GARIS),
                    BorderFactory.createEmptyBorder(0, 14, 0, 8)));
            return l;
        }
    }

    // pengatur tampilan setiap sel di badan tabel
    private class PenggambarSel extends DefaultTableCellRenderer {
        // satu lencana dan satu wadah dipakai ulang untuk semua sel status
        // ini aman karena JTable menggambar sel satu per satu, jadi tidak perlu membuat
        // objek baru tiap sel
        private final Lencana lencana = new Lencana("");
        // wadah dengan FlowLayout supaya lencana tidak melar memenuhi lebar sel
        private final JPanel wadah = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 11));

        PenggambarSel() {
            wadah.add(lencana);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean pilih, boolean f, int r, int c) {
            // urutan prioritas warna latar: baris dipilih, lalu baris di-hover, lalu baris
            // bermasalah, lalu putih biasa
            Color latar = pilih ? Tema.muda(Tema.UTAMA, 0.08)
                    : r == barisHover ? Tema.HOVER
                            : barisMerah(r) ? Tema.muda(Tema.BAHAYA, 0.04) : Tema.PERMUKAAN;
            JComponent hasil;
            if (kolomStatus.contains(t.getColumnName(c))) {
                // kolom status ditampilkan sebagai lencana berwarna
                lencana.atur(String.valueOf(v));
                wadah.setBackground(latar);
                hasil = wadah;
            } else {
                // kolom biasa ditampilkan sebagai teks, kolom pertama dibuat tebal sebagai
                // penanda baris
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, r, c);
                l.setBackground(latar);
                l.setForeground(c == 0 ? Tema.TEKS : Tema.TEKS_2);
                l.setFont(Tema.huruf(c == 0 ? Font.BOLD : Font.PLAIN, 13));
                hasil = l;
            }
            // garis tipis di bawah setiap sel sebagai pemisah antarbaris
            // sel teks diberi jarak kiri 14 px, sel lencana tidak perlu karena jaraknya
            // sudah diatur FlowLayout
            hasil.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.GARIS),
                    hasil == wadah ? BorderFactory.createEmptyBorder() : BorderFactory.createEmptyBorder(0, 14, 0, 8)));
            return hasil;
        }
    }
}