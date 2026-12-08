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

/**
 * Tabel bergaya modern: tanpa garis vertikal, baris tinggi, efek hover,
 * dan kolom status ditampilkan sebagai Lencana berwarna.
 */
public class Tabel extends JTable {

    private final Set<String> kolomStatus;
    private int barisHover = -1;

    public Tabel(String[] kolom, Set<String> kolomStatus) {
        super(new DefaultTableModel(kolom, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        });
        this.kolomStatus = kolomStatus;
        setRowHeight(46);
        setShowGrid(false);
        setIntercellSpacing(new Dimension(0, 0));
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setFillsViewportHeight(true);
        setBackground(Tema.PERMUKAAN);
        getTableHeader().setReorderingAllowed(false);
        getTableHeader().setPreferredSize(new Dimension(0, 38));
        getTableHeader().setDefaultRenderer(new PenggambarKepala());
        setDefaultRenderer(Object.class, new PenggambarSel());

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
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                barisHover = -1;
                repaint();
            }
        });
    }

    public DefaultTableModel data() {
        return (DefaultTableModel) getModel();
    }

    public void lebar(int... px) {
        for (int i = 0; i < px.length && i < getColumnCount(); i++) getColumnModel().getColumn(i).setPreferredWidth(px[i]);
    }

    public String nilaiTerpilih(int kolom) {
        int r = getSelectedRow();
        return r < 0 ? null : String.valueOf(getValueAt(r, kolom));
    }

    public JScrollPane gulir() {
        JScrollPane sp = Tema.gulir(this);
        sp.getViewport().setOpaque(true);
        sp.getViewport().setBackground(Tema.PERMUKAAN);
        sp.setColumnHeaderView(getTableHeader());
        return sp;
    }

    /** Baris diberi latar kemerahan kalau kolom "Status"-nya bermasalah (terlambat, hilang, ...). */
    private boolean barisMerah(int r) {
        if (!kolomStatus.contains("Status")) return false;
        int c = getColumnModel().getColumnIndex("Status");
        return Tema.warnaStatus(String.valueOf(getValueAt(r, c))) == Tema.BAHAYA;
    }

    private class PenggambarKepala extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, r, c);
            l.setText(String.valueOf(v).toUpperCase());
            l.setFont(Tema.huruf(Font.BOLD, 11));
            l.setForeground(Tema.TEKS_2);
            l.setBackground(Tema.LATAR);
            l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, Tema.GARIS),
                    BorderFactory.createEmptyBorder(0, 14, 0, 8)));
            return l;
        }
    }

    private class PenggambarSel extends DefaultTableCellRenderer {
        private final Lencana lencana = new Lencana("");
        private final JPanel wadah = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 11));

        PenggambarSel() {
            wadah.add(lencana);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean pilih, boolean f, int r, int c) {
            Color latar = pilih ? Tema.muda(Tema.UTAMA, 0.08)
                    : r == barisHover ? Tema.HOVER
                    : barisMerah(r) ? Tema.muda(Tema.BAHAYA, 0.04) : Tema.PERMUKAAN;
            JComponent hasil;
            if (kolomStatus.contains(t.getColumnName(c))) {
                lencana.atur(String.valueOf(v));
                wadah.setBackground(latar);
                hasil = wadah;
            } else {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, r, c);
                l.setBackground(latar);
                l.setForeground(c == 0 ? Tema.TEKS : Tema.TEKS_2);
                l.setFont(Tema.huruf(c == 0 ? Font.BOLD : Font.PLAIN, 13));
                hasil = l;
            }
            hasil.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.GARIS),
                    hasil == wadah ? BorderFactory.createEmptyBorder() : BorderFactory.createEmptyBorder(0, 14, 0, 8)));
            return hasil;
        }
    }
}
