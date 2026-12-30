package store;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import static store.Database.*;
import static store.Accounts.*;

public final class Catalog {
    public record Category(long id, String name) {
        @Override public String toString() { return name; }
    }
    public record Product(long id, String name, Category category, BigDecimal price, int stock, long revision) {}
    public record Inventory(List<Category> categories, List<Product> products) {}
    public record PriceChange(String time, String product, BigDecimal before, BigDecimal after, String by) {}

    private static final String PRODUCTS = """
        SELECT p.id,p.name,c.id,c.name,p.price,p.stock,p.revision
        FROM products p JOIN categories c ON p.category_id=c.id WHERE p.active=1
        """;
    private final Database db;
    public Catalog(Database db) { this.db = db; }

    private static Product product(ResultSet r) throws SQLException {
        return new Product(r.getLong(1), r.getString(2), new Category(r.getLong(3), r.getString(4)),
                r.getBigDecimal(5), r.getInt(6), r.getLong(7));
    }

    static Product lock(Connection c, long id) throws SQLException {
        return query(c, PRODUCTS + " AND p.id=? FOR UPDATE", Catalog::product, id)
                .stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Item unavailable. Refresh your basket."));
    }

    public Inventory load() throws SQLException {
        return db.transaction(c -> new Inventory(
                query(c, "SELECT id,name FROM categories ORDER BY name", r -> new Category(r.getLong(1), r.getString(2))),
                query(c, PRODUCTS + " ORDER BY p.name", Catalog::product)));
    }

    static String label(String input) {
        String s = input.strip();
        if (s.isBlank() || s.length() > 60 || s.contains("<") || s.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Enter a valid name of up to 60 characters.");
        return s;
    }

    public void category(User admin, Category old, String name) throws SQLException {
        db.transaction(c -> {
            require(c, admin, true);
            if (old == null) update(c, "INSERT INTO categories(name) VALUES (?)", label(name));
            else if (name != null) update(c, "UPDATE categories SET name=? WHERE id=?", label(name), old.id());
            else update(c, "DELETE FROM categories WHERE id=?", old.id());
            return null;
        });
    }

    public void save(User admin, Product old, String name, Category category, BigDecimal price, int stock) throws SQLException {
        if (category == null || price.signum() <= 0 || price.scale() > 2 || price.compareTo(new BigDecimal("99999999.99")) > 0
                || stock < 0 || stock > 1_000_000)
            throw new IllegalArgumentException("Check category, positive price (up to two decimals) and stock (0–1,000,000).");
        db.transaction(c -> {
            require(c, admin, true);
            if (old == null) {
                update(c, "INSERT INTO products(name,category_id,price,stock) VALUES (?,?,?,?)",
                        label(name), category.id(), price, stock);
            } else {
                Product current = lock(c, old.id());
                if (current.revision() != old.revision()) throw stale();
                update(c, "UPDATE products SET name=?,category_id=?,price=?,stock=?,revision=revision+1 WHERE id=?",
                        label(name), category.id(), price, stock, old.id());
                if (current.price().compareTo(price) != 0)
                    update(c, "INSERT INTO price_changes(product_id,changed_by,old_price,new_price) VALUES (?,?,?,?)",
                            old.id(), admin.id(), current.price(), price);
            }
            return null;
        });
    }

    public void archive(User admin, Product old) throws SQLException {
        db.transaction(c -> {
            require(c, admin, true);
            if (update(c, "UPDATE products SET active=0,revision=revision+1 WHERE id=? AND revision=? AND active=1",
                    old.id(), old.revision()) != 1) throw stale();
            return null;
        });
    }

    private static IllegalArgumentException stale() {
        return new IllegalArgumentException("This product changed. Refresh inventory before editing.");
    }

    public List<PriceChange> prices(User admin) throws SQLException {
        return db.transaction(c -> {
            require(c, admin, true);
            return query(c, """
                SELECT h.changed_at,p.name,h.old_price,h.new_price,a.username FROM price_changes h
                JOIN products p ON p.id=h.product_id JOIN accounts a ON a.id=h.changed_by ORDER BY h.id DESC
                """, r -> new PriceChange(r.getTimestamp(1).toString(), r.getString(2),
                    r.getBigDecimal(3), r.getBigDecimal(4), r.getString(5)));
        });
    }
}
