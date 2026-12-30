package store;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import static store.Database.*;
import static store.Accounts.*;
import static store.Basket.*;
import store.Catalog.Product;

public final class Sales {
    public record SoldItem(String name, int quantity, BigDecimal price, BigDecimal discount) {
        public BigDecimal net() { return price.multiply(BigDecimal.valueOf(quantity)).subtract(discount); }
        @Override public String toString() { return name + " × " + quantity; }
    }
    public record Receipt(long id, String time, List<SoldItem> items, String coupon, Quote quote) {}
    public record Summary(String category, long units, BigDecimal gross, BigDecimal discount, BigDecimal net) {}
    private final Database db;
    public Sales(Database db) { this.db = db; }

    public long checkout(User customer, List<Line> basket, Coupon coupon) throws SQLException {
        if (basket.isEmpty()) throw new IllegalArgumentException("Your basket is empty.");
        // Lock in product ID order, independent of the order in which shoppers added items.
        List<Line> request = basket.stream().sorted(Comparator.comparingLong(l -> l.product().id())).toList();
        return db.transaction(c -> {
            require(c, customer, false);
            List<Line> confirmed = new ArrayList<>();
            long previous = -1;
            for (Line line : request) {
                Product p = Catalog.lock(c, line.product().id());
                if (p.id() == previous || p.price().compareTo(line.product().price()) != 0
                        || !p.name().equals(line.product().name()))
                    throw new IllegalArgumentException("Product changed. Refresh and review your basket.");
                confirmed.add(new Line(p, line.quantity()));
                previous = p.id();
            }
            Quote bill = quote(confirmed, coupon);
            long id = insert(c, "INSERT INTO orders(account_id,coupon,subtotal,discount,total) VALUES (?,?,?,?,?)",
                    customer.id(), coupon.name(), bill.subtotal(), bill.discount(), bill.total());

            // Differences of rounded running discounts sum exactly to the order discount.
            BigDecimal running = BigDecimal.ZERO;
            for (Line line : confirmed) {
                Product p = line.product();
                BigDecimal next = running.add(line.amount());
                BigDecimal saving = discount(next, coupon).subtract(discount(running, coupon));
                running = next;
                if (update(c, "UPDATE products SET stock=stock-?, revision=revision+1 WHERE id=? AND stock>=?",
                        line.quantity(), p.id(), line.quantity()) != 1)
                    throw new IllegalArgumentException("Stock changed. Refresh the catalog.");
                update(c, """
                    INSERT INTO order_items(order_id,product_id,product_name,category_name,unit_price,quantity,discount)
                    VALUES (?,?,?,?,?,?,?)
                    """, id, p.id(), p.name(), p.category().name(), p.price(), line.quantity(), saving);
            }
            return id;
        });
    }

    public List<Receipt> orders(User customer) throws SQLException {
        return db.transaction(c -> {
            require(c, customer, false);
            Map<Long, Receipt> receipts = new LinkedHashMap<>();
            String sql = """
                SELECT o.id,o.placed_at,o.coupon,o.subtotal,o.discount,o.total,
                       i.product_name,i.quantity,i.unit_price,i.discount
                FROM orders o JOIN order_items i ON i.order_id=o.id
                WHERE o.account_id=? ORDER BY o.id DESC,i.product_id
                """;
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, customer.id());
                try (ResultSet r = ps.executeQuery()) {
                    while (r.next()) {
                        long id = r.getLong(1);
                        if (!receipts.containsKey(id))
                            receipts.put(id, new Receipt(id, r.getTimestamp(2).toString(), new ArrayList<>(),
                                    r.getString(3), new Quote(r.getBigDecimal(4), r.getBigDecimal(5), r.getBigDecimal(6))));
                        receipts.get(id).items().add(new SoldItem(r.getString(7), r.getInt(8),
                                r.getBigDecimal(9), r.getBigDecimal(10)));
                    }
                }
            }
            return List.copyOf(receipts.values());
        });
    }

    public List<Summary> report(User admin) throws SQLException {
        return db.transaction(c -> {
            require(c, admin, true);
            return query(c, """
                SELECT category_name,SUM(quantity),SUM(unit_price*quantity),SUM(discount),
                       SUM(unit_price*quantity-discount)
                FROM order_items GROUP BY category_name ORDER BY 5 DESC,1
                """, r -> new Summary(r.getString(1), r.getLong(2), r.getBigDecimal(3),
                    r.getBigDecimal(4), r.getBigDecimal(5)));
        });
    }
}
