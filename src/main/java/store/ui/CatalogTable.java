package store.ui;

import javax.swing.*;
import javax.swing.event.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.List;
import store.Catalog.*;
import static store.ui.Views.*;

final class CatalogTable {
    final Grid grid;
    final JPanel view = card(15);
    final List<Product> shown = new ArrayList<>();
    private final JTextField search = new JTextField();
    private final JComboBox<Category> categories = new JComboBox<>();
    private final JTextField max = new JTextField(7);
    private final JLabel count = label("", 12, SUB, false);
    private final Inventory inventory;
    private final boolean admin;

    CatalogTable(Inventory inventory, boolean admin) {
        this.inventory = inventory;
        this.admin = admin;
        grid = admin ? new Grid("Product", "Category", "Price", "Stock", "Status")
                : new Grid("Product", "Category", "Price", "Stock");
        if (admin) grid.widths(250, 180, 140, 90, 115);
        else grid.widths(190, 115, 90, 60);
        search.putClientProperty("JTextField.placeholderText", "Search products");
        max.putClientProperty("JTextField.placeholderText", "Max ₹");
        categories.addItem(new Category(0, "All categories"));
        inventory.categories().forEach(categories::addItem);
        categories.setPreferredSize(new Dimension(148, 38));
        view.add(pair(search, row(categories, max)), BorderLayout.NORTH);
        view.add(grid);
        view.add(count, BorderLayout.SOUTH);
        DocumentListener listener = new DocumentListener() {
            public void changedUpdate(DocumentEvent e) { filter(); }
            public void insertUpdate(DocumentEvent e) { filter(); }
            public void removeUpdate(DocumentEvent e) { filter(); }
        };
        search.getDocument().addDocumentListener(listener);
        max.getDocument().addDocumentListener(listener);
        categories.addActionListener(e -> filter());
        filter();
    }

    private void filter() {
        shown.clear();
        grid.clear();
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        Category cat = (Category) categories.getSelectedItem();
        String limit = max.getText().strip();
        if (!limit.isEmpty() && !limit.matches("[0-9]{1,8}([.][0-9]{0,2})?")) {
            count.setText("Enter a valid maximum price.");
            return;
        }
        for (Product p : inventory.products()) {
            if (!p.name().toLowerCase(Locale.ROOT).contains(query) || (cat.id() != 0 && cat.id() != p.category().id())
                    || (!limit.isEmpty() && p.price().compareTo(new BigDecimal(limit)) > 0)) continue;
            shown.add(p);
            String state = p.stock() == 0 ? "Sold out" : p.stock() < 5 ? "Low stock" : "In stock";
            if (admin) grid.addRow(p.name(), p.category(), money(p.price()), p.stock(), state);
            else grid.addRow(p.name(), p.category(), money(p.price()), p.stock());
        }
        count.setText(shown.size() + " of " + inventory.products().size() + " products");
    }
}
