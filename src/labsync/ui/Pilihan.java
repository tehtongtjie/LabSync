package labsync.ui;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.Path2D;

/**
 * Dropdown dengan tampilan yang sama seperti Isian: sudut bulat, garis fokus
 * indigo, panah tipis.
 */
public class Pilihan extends JComboBox<String> {

    public Pilihan() {
        setUI(new Tampilan());
        setOpaque(false);
        setFont(Tema.huruf(Font.PLAIN, 15));
        setForeground(Tema.TEKS);
        setBackground(Tema.PERMUKAAN);
        setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 6));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setMaximumRowCount(8);
        setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean dipilih,
                    boolean fokus) {
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, dipilih, false);
                l.setFont(Tema.huruf(Font.PLAIN, 14));
                if (index < 0) {
                    // nilai yang tampil di kotak tertutup
                    l.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
                    l.setOpaque(false);
                    l.setForeground(Tema.TEKS);
                } else {
                    l.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
                    l.setOpaque(true);
                    l.setBackground(dipilih ? Tema.muda(Tema.UTAMA, 0.10) : Tema.PERMUKAAN);
                    l.setForeground(dipilih ? Tema.UTAMA : Tema.TEKS);
                }
                return l;
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Tema.halus(g2);
        int w = getWidth(), h = getHeight();
        boolean fokus = hasFocus() || isPopupVisible();
        if (fokus) {
            g2.setColor(Tema.muda(Tema.UTAMA, 0.18));
            g2.setStroke(new BasicStroke(4f));
            g2.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
        }
        g2.setColor(Tema.PERMUKAAN);
        g2.fillRoundRect(2, 2, w - 5, h - 5, 10, 10);
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(fokus ? Tema.UTAMA : Tema.GARIS_TEBAL);
        g2.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
        g2.dispose();
        super.paintComponent(g);
    }

    private static class Tampilan extends BasicComboBoxUI {
        @Override
        protected JButton createArrowButton() {
            JButton b = new JButton() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    Tema.halus(g2);
                    int cx = getWidth() / 2 - 2, cy = getHeight() / 2;
                    Path2D p = new Path2D.Double();
                    p.moveTo(cx - 5, cy - 2.5);
                    p.lineTo(cx, cy + 2.5);
                    p.lineTo(cx + 5, cy - 2.5);
                    g2.setColor(Tema.TEKS_2);
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(p);
                    g2.dispose();
                }
            };
            b.setBorder(BorderFactory.createEmptyBorder());
            b.setContentAreaFilled(false);
            b.setFocusable(false);
            b.setPreferredSize(new Dimension(30, 10));
            return b;
        }

        @Override
        public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
            // latar sudah digambar Pilihan.paintComponent
        }

        @Override
        protected ComboPopup createPopup() {
            BasicComboPopup p = new BasicComboPopup(comboBox) {
                @Override
                protected void configurePopup() {
                    super.configurePopup();
                    setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(Tema.GARIS_TEBAL),
                            BorderFactory.createEmptyBorder(4, 0, 4, 0)));
                    setBackground(Tema.PERMUKAAN);
                }
            };
            ((JComponent) p.getList()).setBorder(BorderFactory.createEmptyBorder());
            p.getList().setBackground(Tema.PERMUKAAN);
            return p;
        }
    }
}