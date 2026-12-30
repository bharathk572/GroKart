package store.ui;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;
import store.Catalog.*;
import store.Sales.Summary;
import static store.ui.Views.*;

final class AdminPages {
    private final StoreWindow w;
    AdminPages(StoreWindow window) { w = window; }

    void inventory() {
        w.run(w.catalog::load, data -> {
            CatalogTable list = new CatalogTable(data, true);
            int low = 0, empty = 0;
            BigDecimal value = BigDecimal.ZERO;
            for (Product p : data.products()) {
                if (p.stock() == 0) empty++;
                else if (p.stock() < 5) low++;
                value = value.add(p.price().multiply(BigDecimal.valueOf(p.stock())));
            }
            JPanel content = panel(16);
            content.add(metrics(metric("Products", String.valueOf(data.products().size())), metric("Stock at retail", money(value)),
                    metric("Low stock", String.valueOf(low)), metric("Sold out", String.valueOf(empty))), BorderLayout.NORTH);
            content.add(list.view);
            content.add(pair(label("Low stock means fewer than five units remaining.", 12, SUB, false), row(
                    button("Archive", () -> list.grid.selected(i -> archive(list.shown.get(i)))),
                    button("Edit product", () -> list.grid.selected(i -> edit(list.shown.get(i), data.categories()))))),
                    BorderLayout.SOUTH);
            w.page("Inventory", "Manage products, prices and stock levels.", content, row(
                    button("Refresh", this::inventory), primary("+  Add product", () -> edit(null, data.categories()))));
        });
    }

    private void archive(Product product) {
        if (w.confirm("Archive product", "Remove " + product.name() + " from the catalog? Past sales will be kept."))
            w.run(() -> { w.catalog.archive(w.user, product); return true; }, ok -> inventory());
    }

    private void edit(Product old, List<Category> categories) {
        if (categories.isEmpty()) { w.error("Add a category first."); return; }
        JTextField name = new JTextField(old == null ? "" : old.name(), 24);
        JComboBox<Category> category = new JComboBox<>(categories.toArray(Category[]::new));
        if (old != null) category.setSelectedItem(old.category());
        JTextField price = new JTextField(old == null ? "" : old.price().toPlainString());
        JTextField stock = new JTextField(old == null ? "0" : String.valueOf(old.stock()));
        JPanel form = stack(12, field("Product name", name), field("Category", category), field("Price (₹)", price),
                field("Units in stock", stock));
        while (w.confirm(old == null ? "Add product" : "Edit product", form)) {
            if (!price.getText().strip().matches("[0-9]{1,8}([.][0-9]{1,2})?") || !stock.getText().strip().matches("[0-9]{1,7}")) {
                w.error("Use a decimal price and whole units of stock.");
                continue;
            }
            String title = name.getText();
            Category cat = (Category) category.getSelectedItem();
            BigDecimal amount = new BigDecimal(price.getText().strip());
            int units = Integer.parseInt(stock.getText().strip());
            w.run(() -> { w.catalog.save(w.user, old, title, cat, amount, units); return true; }, ok -> inventory());
            return;
        }
    }

    void categories() {
        w.run(w.catalog::load, data -> {
            Grid grid = new Grid("Category", "Active products");
            for (Category c : data.categories())
                grid.addRow(c.name(), data.products().stream().filter(p -> p.category().equals(c)).count());
            w.page("Categories", "Only categories without linked products can be deleted.", table(grid),
                    row(button("Delete", () -> grid.selected(i -> change(data.categories().get(i), true))),
                        button("Rename", () -> grid.selected(i -> change(data.categories().get(i), false))),
                        primary("+  Add category", () -> change(null, false))));
        });
    }

    private void change(Category old, boolean delete) {
        if (delete && !w.confirm("Delete category", "Delete " + old + "?")) return;
        String name = delete ? null : JOptionPane.showInputDialog(w, "Category name", old == null ? "" : old.name());
        if (!delete && name == null) return;
        w.run(() -> { w.catalog.category(w.user, old, name); return true; }, ok -> categories());
    }

    void accounts() {
        w.run(() -> w.accounts.list(w.user), users -> {
            Grid grid = new Grid("Username", "Role", "Status");
            for (var u : users) grid.addRow(u.name(), u.admin() ? "Administrator" : "Customer", u.active() ? "Active" : "Disabled");
            w.page("Accounts", "Disable access without deleting past orders.", table(grid),
                    row(button("Enable / disable", () -> grid.selected(i -> manage(users.get(i), false))),
                        primary("Promote to admin", () -> grid.selected(i -> manage(users.get(i), true)))));
        });
    }

    private void manage(store.Accounts.User target, boolean promote) {
        if (target.admin() || (promote && !target.active())) { w.error("Choose an eligible customer."); return; }
        String action = promote ? "Give administrator access to " : target.active() ? "Disable " : "Enable ";
        if (w.confirm("Account access", action + target.name() + "?"))
            w.run(() -> { w.accounts.manage(w.user, target, promote); return true; }, ok -> accounts());
    }

    void prices() {
        w.run(() -> w.catalog.prices(w.user), prices -> {
            Grid grid = new Grid("Time", "Product", "Old price", "New price", "Changed by");
            grid.widths(210, 180, 110, 110, 130);
            for (var p : prices) grid.addRow(p.time().substring(0, 16), p.product(), money(p.before()), money(p.after()), p.by());
            w.page("Price history", prices.isEmpty() ? "No price changes yet." : "Price changes across the catalog.",
                    table(grid), button("Refresh", this::prices));
        });
    }

    void report() {
        w.run(() -> w.sales.report(w.user), rows -> {
            Grid grid = new Grid("Category", "Units sold", "Gross sales", "Discounts", "Net sales");
            BigDecimal gross = BigDecimal.ZERO, savings = BigDecimal.ZERO;
            for (Summary s : rows) {
                grid.addRow(s.category(), s.units(), money(s.gross()), money(s.discount()), money(s.net()));
                gross = gross.add(s.gross());
                savings = savings.add(s.discount());
            }
            JPanel p = panel(18);
            p.add(metrics(metric("Gross sales", money(gross)), metric("Discounts", money(savings)),
                    metric("Net sales", money(gross.subtract(savings)))), BorderLayout.NORTH);
            p.add(table(grid));
            w.page("Sales report", rows.isEmpty() ? "No sales recorded yet." : "All orders grouped by category at checkout.",
                    p, button("Refresh", this::report));
        });
    }

    static JPanel table(Grid grid) {
        JPanel p = card(16);
        p.add(grid);
        return p;
    }
}
