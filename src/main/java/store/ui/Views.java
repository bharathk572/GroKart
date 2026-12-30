package store.ui;

import com.formdev.flatlaf.ui.FlatLineBorder;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.IntConsumer;

final class Views {
    static final String APP_NAME = "TillMint";
    static final Color NAVY = new Color(0x142D3C), GREEN = new Color(0x08735C),
            INK = new Color(0x182F40), SUB = new Color(0x566B79), BG = new Color(0xF3F6F7),
            RULE = new Color(0xDCE4E8), MINT = new Color(0xB9F4CE), PAPER = Color.WHITE;
    static final Font FONT = new Font("SansSerif", Font.PLAIN, 14);

    static void theme() {
        UIManager.put("defaultFont", FONT);
        UIManager.put("Button.arc", 12);
        UIManager.put("Component.arc", 10);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("Button.margin", new Insets(8, 15, 8, 15));
        UIManager.put("Button.background", PAPER);
        UIManager.put("Component.focusColor", GREEN);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("TextField.margin", new Insets(7, 10, 7, 10));
        UIManager.put("PasswordField.margin", new Insets(7, 10, 7, 10));
        UIManager.put("ComboBox.padding", new Insets(7, 8, 7, 8));
        UIManager.put("OptionPane.background", PAPER);
        UIManager.put("Panel.background", PAPER);
        UIManager.put("Label.foreground", INK);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("ScrollBar.width", 10);
    }

    static String money(BigDecimal v) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return "₹" + f.format(v);
    }

    static JLabel label(String text, int size, Color color, boolean bold) {
        JLabel l = new JLabel(text);
        l.setFont(FONT.deriveFont(bold ? Font.BOLD : Font.PLAIN, (float) size));
        l.setForeground(color);
        return l;
    }

    static JPanel panel(int gap) {
        JPanel p = new JPanel(new BorderLayout(gap, gap));
        p.setOpaque(false);
        return p;
    }

    static JPanel card(int padding) {
        JPanel p = panel(14);
        p.setOpaque(true);
        p.setBackground(PAPER);
        p.setBorder(new FlatLineBorder(new Insets(padding, padding, padding, padding), RULE, 1, 14));
        return p;
    }

    static JPanel stack(int gap, JComponent... rows) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        for (JComponent row : rows) {
            if (p.getComponentCount() != 0) p.add(Box.createVerticalStrut(gap));
            row.setAlignmentX(0);
            row.setMaximumSize(new Dimension(32767, row.getPreferredSize().height));
            p.add(row);
        }
        return p;
    }

    static JPanel row(JComponent... controls) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 0));
        p.setOpaque(false);
        for (JComponent item : controls) p.add(item);
        return p;
    }

    static JPanel pair(JComponent left, JComponent right) {
        JPanel p = panel(8);
        p.add(left);
        p.add(right, BorderLayout.EAST);
        return p;
    }

    static JPanel field(String title, JComponent input) {
        return stack(6, label(title, 13, SUB, true), input);
    }

    static JButton button(String text, Runnable action) {
        JButton b = new JButton(text);
        b.setForeground(INK);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> action.run());
        return b;
    }

    static JButton primary(String text, Runnable action) {
        JButton b = button(text, action);
        b.setBackground(GREEN);
        b.setForeground(PAPER);
        b.setFont(FONT.deriveFont(Font.BOLD));
        return b;
    }

    static JLabel brand() {
        JLabel l = label(APP_NAME, 23, PAPER, true);
        l.setIconTextGap(10);
        l.setIcon(new ImageIcon(new java.awt.image.BaseMultiResolutionImage(icon(36), icon(72), icon(108))));
        return l;
    }

    static BufferedImage icon(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.scale(size / 36.0, size / 36.0);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(NAVY);
        g.fillRoundRect(0, 0, 36, 36, 10, 10);
        g.setColor(MINT);
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawRoundRect(12, 5, 12, 16, 12, 12);
        g.fillRoundRect(5, 12, 26, 20, 7, 7);
        g.setColor(NAVY);
        g.drawPolyline(new int[]{12,16,24}, new int[]{22,26,18}, 3);
        g.dispose();
        return image;
    }

    static JPanel metric(String name, String value) {
        JPanel p = card(15);
        p.add(stack(5, label(name, 13, SUB, false), label(value, 21, INK, true)));
        return p;
    }

    static JPanel metrics(JPanel... items) {
        JPanel p = new JPanel(new GridLayout(1, items.length, 14, 0));
        p.setOpaque(false);
        for (JPanel item : items) p.add(item);
        return p;
    }

    static final class Grid extends JScrollPane {
        final DefaultTableModel model;
        final JTable table;

        Grid(String... columns) {
            model = new DefaultTableModel(columns, 0) {
                public boolean isCellEditable(int r, int c) { return false; }
            };
            table = new JTable(model);
            table.setRowHeight(41);
            table.setForeground(INK);
            table.setGridColor(RULE);
            table.setSelectionBackground(new Color(0xDDF4EB));
            table.setSelectionForeground(GREEN);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setFillsViewportHeight(true);
            table.getTableHeader().setReorderingAllowed(false);
            table.getTableHeader().setPreferredSize(new Dimension(0, 37));
            table.getTableHeader().setBackground(BG);
            table.getTableHeader().setForeground(SUB);
            table.getTableHeader().setFont(FONT.deriveFont(Font.BOLD, 12f));
            table.getTableHeader().setDefaultRenderer((t, value, selected, focus, r, col) -> {
                JLabel header = label(value.toString(), 12, SUB, true);
                header.setBorder(new EmptyBorder(0, 10, 0, 6));
                header.setOpaque(true);
                header.setBackground(BG);
                return header;
            });
            table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                                          boolean focus, int r, int col) {
                    super.getTableCellRendererComponent(t, value, selected, false, r, col);
                    setBorder(new EmptyBorder(0, 10, 0, 6));
                    setFont(FONT.deriveFont(col == 0 ? Font.BOLD : Font.PLAIN, 13f));
                    setForeground(selected ? GREEN : INK);
                    if ("Status".equals(columns[col])) {
                        boolean good = "In stock".equals(value) || "Active".equals(value);
                        setForeground(good ? GREEN : new Color(0xA14B14));
                        setFont(FONT.deriveFont(Font.BOLD, 12f));
                    }
                    setToolTipText(String.valueOf(value));
                    return this;
                }
            });
            setViewportView(table);
            setBorder(BorderFactory.createEmptyBorder());
            setPreferredSize(new Dimension(150, 190));
        }

        void widths(int... widths) {
            for (int i = 0; i < widths.length; i++)
                table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        void addRow(Object... values) { model.addRow(values); }
        void clear() { model.setRowCount(0); }
        void selected(IntConsumer action) {
            int index = table.getSelectedRow();
            if (index >= 0) action.accept(index);
            else JOptionPane.showMessageDialog(this, "Select a row first.");
        }
    }
}
