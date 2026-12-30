package store.ui;

import store.Basket.*;
import static store.Basket.quote;
import store.Catalog.*;
import javax.swing.*;
import java.awt.*;
import java.util.List;
import static store.ui.Views.*;

final class Shop {
    private final StoreWindow w;
    private final Grid cart = new Grid("Item", "Qty", "Amount");
    private final JComboBox<Coupon> coupons = new JComboBox<>(Coupon.values());
    private final JLabel subtotal = label("", 14, INK, false);
    private final JLabel savings = label("", 14, GREEN, false);
    private final JLabel total = label("", 20, INK, true);
    private final JButton checkout = primary("Checkout", this::checkout);

    Shop(StoreWindow window) {
        w = window;
        coupons.setSelectedItem(w.selectedCoupon);
        coupons.addActionListener(e -> { w.selectedCoupon = coupon(); update(); });
    }

    void catalog() {
        w.run(w.catalog::load, data -> {
            CatalogTable list = new CatalogTable(data, false);
            JPanel content = panel(15);
            JPanel left = panel(12);
            left.add(list.view);
            JSpinner qty = new JSpinner(new SpinnerNumberModel(1, 1, 1000000, 1));
            qty.setPreferredSize(new Dimension(90, 38));
            JButton add = primary("+  Add to basket", () -> list.grid.selected(i -> {
                try {
                    qty.commitEdit();
                    w.basket.add(list.shown.get(i), (int)qty.getValue());
                    qty.setValue(1);
                    update();
                } catch (java.text.ParseException e) { w.error("Enter a whole quantity."); }
                catch (IllegalArgumentException e) { w.error(e.getMessage()); }
            }));
            left.add(pair(row(label("Quantity", 13, SUB, true), qty), add), BorderLayout.SOUTH);
            content.add(left);
            content.add(basketPanel(), BorderLayout.EAST);
            update();
            w.page("Shop", "Browse the catalog and add products to your basket.", content, button("Refresh", this::refresh));
        });
    }

    private void refresh() {
        if (!w.basket.lines().isEmpty() && !w.confirm("Refresh products", "Clear your basket and reload current stock?")) return;
        w.basket.clear();
        coupons.setSelectedItem(Coupon.NONE);
        catalog();
    }

    private JPanel basketPanel() {
        JPanel p = card(16);
        p.setPreferredSize(new Dimension(331, 0));
        cart.widths(143, 53, 100);
        p.add(pair(label("Basket", 20, INK, true), button("Remove", () -> cart.selected(i -> {
            w.basket.remove(w.basket.lines().get(i).product().id());
            update();
        }))), BorderLayout.NORTH);
        p.add(cart);
        p.add(stack(13, field("Coupon", coupons),
                pair(label("Subtotal", 14, SUB, false), subtotal),
                pair(label("Discount", 14, SUB, false), savings),
                new JSeparator(), pair(label("Total", 18, INK, true), total), checkout), BorderLayout.SOUTH);
        return p;
    }

    private Coupon coupon() { return (Coupon)coupons.getSelectedItem(); }

    private void update() {
        cart.clear();
        List<Line> lines = w.basket.lines();
        for (Line l : lines) cart.addRow(l.product().name(), l.quantity(), money(l.amount()));
        Quote bill = quote(lines, coupon());
        subtotal.setText(money(bill.subtotal()));
        savings.setText("− " + money(bill.discount()));
        total.setText(money(bill.total()));
        checkout.setEnabled(!lines.isEmpty());
    }

    private void checkout() {
        List<Line> lines = w.basket.lines();
        Coupon code = coupon();
        String amount = money(quote(lines, code).total());
        if (!w.confirm("Confirm checkout", "Place this order for " + amount + "? This is a simulated payment.")) return;
        w.run(() -> w.sales.checkout(w.user, lines, code), id -> {
            w.basket.clear();
            coupons.setSelectedItem(Coupon.NONE);
            update();
            JOptionPane.showMessageDialog(w, "Order #" + id + " placed for " + amount + ".");
            catalog();
        });
    }

    void orders() {
        w.run(() -> w.sales.orders(w.user), orders -> {
            Grid grid = new Grid("Order", "Date", "Items", "Coupon", "Discount", "Total");
            grid.widths(75, 160, 310, 110, 95, 95);
            for (var r : orders) grid.addRow("#" + r.id(), r.time().substring(0, 16),
                    String.join(", ", r.items().stream().map(Object::toString).toList()), r.coupon(),
                    money(r.quote().discount()), money(r.quote().total()));
            w.page("My orders", orders.isEmpty() ? "Your first order will appear here." : "Completed purchases, newest first.",
                    AdminPages.table(grid), row(button("Refresh", this::orders),
                            primary("View receipt", () -> grid.selected(i -> receipt(orders.get(i))))));
        });
    }

    private void receipt(store.Sales.Receipt order) {
        Grid lines = new Grid("Product", "Quantity", "Unit price", "Discount", "Net");
        lines.setPreferredSize(new Dimension(600, 220));
        lines.widths(200, 80, 100, 100, 100);
        for (var item : order.items())
            lines.addRow(item.name(), item.quantity(), money(item.price()), money(item.discount()), money(item.net()));
        var bill = order.quote();
        JPanel receipt = stack(12, label(order.time().substring(0, 16), 14, SUB, false), lines,
                pair(label("Subtotal", 14, SUB, false), label(money(bill.subtotal()), 14, INK, false)),
                pair(label("Discount   ·   " + order.coupon(), 14, SUB, false), label(money(bill.discount()), 14, GREEN, false)),
                pair(label("Total", 17, INK, true), label(money(bill.total()), 17, INK, true)));
        JOptionPane.showMessageDialog(w, receipt, "Order #" + order.id(), JOptionPane.PLAIN_MESSAGE);
    }
}
