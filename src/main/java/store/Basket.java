package store;

import java.math.*;
import java.util.*;
import store.Catalog.Product;

public final class Basket {
    public enum Coupon {
        NONE(0), BULK5(5), SAVE10(10), FESTIVE20(20);
        final int percent;
        Coupon(int percent) { this.percent = percent; }
        public String toString() { return this == NONE ? "No discount" : name() + "   ·   " + percent + "% off"; }
    }
    public record Line(Product product, int quantity) {
        public Line {
            if (quantity <= 0 || quantity > product.stock())
                throw new IllegalArgumentException("Only " + product.stock() + " available for " + product.name() + ".");
        }
        public BigDecimal amount() { return product.price().multiply(BigDecimal.valueOf(quantity)); }
    }
    public record Quote(BigDecimal subtotal, BigDecimal discount, BigDecimal total) {}
    private final Map<Long, Line> items = new LinkedHashMap<>();

    public void add(Product product, int quantity) {
        if (quantity <= 0 || quantity > product.stock()) throw new IllegalArgumentException("Check available stock.");
        Line old = items.get(product.id());
        items.put(product.id(), new Line(product, quantity + (old == null ? 0 : old.quantity())));
    }

    public void remove(long id) { items.remove(id); }
    public void clear() { items.clear(); }
    public List<Line> lines() { return List.copyOf(items.values()); }

    public static BigDecimal discount(BigDecimal amount, Coupon coupon) {
        return amount.multiply(BigDecimal.valueOf(coupon.percent)).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    public static Quote quote(List<Line> lines, Coupon coupon) {
        BigDecimal subtotal = lines.stream().map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = discount(subtotal, coupon);
        return new Quote(subtotal, discount, subtotal.subtract(discount));
    }
}
