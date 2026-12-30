package store;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static store.Catalog.*;
import static store.Basket.*;

class StoreTest {
    private final Product apple = new Product(1, "Apple", new Category(1, "Fruit"), new BigDecimal("50.00"), 22, 0);

    @Test void quantityIncludesExistingBasket() {
        Basket b = new Basket();
        b.add(apple, 15);
        assertThrows(IllegalArgumentException.class, () -> b.add(apple, 15));
        assertEquals(15, b.lines().get(0).quantity());
        assertThrows(IllegalArgumentException.class, () -> b.add(apple, 0));
        b.remove(apple.id());
        assertTrue(b.lines().isEmpty());
    }

    @Test void couponsAndRounding() {
        Basket b = new Basket();
        b.add(apple, 2);
        assertEquals(new BigDecimal("90.00"), quote(b.lines(), Coupon.SAVE10).total());
        assertEquals(new BigDecimal("80.00"), quote(b.lines(), Coupon.FESTIVE20).total());
        assertEquals(new BigDecimal("95.00"), quote(b.lines(), Coupon.BULK5).total());
        assertEquals(new BigDecimal("100.00"), quote(b.lines(), Coupon.NONE).total());
        assertEquals(new BigDecimal("0.01"), discount(new BigDecimal("0.05"), Coupon.SAVE10));
    }

    @Test void hashesUseIndependentSalts() {
        char[] example = "a test passphrase".toCharArray();
        String stored = Passwords.hash(example);
        assertTrue(stored.startsWith("$argon2id$"));
        assertNotEquals(stored, Passwords.hash(example));
        assertTrue(Passwords.matches(example, stored));
        assertFalse(Passwords.matches("wrong".toCharArray(), stored));
        assertThrows(IllegalArgumentException.class, () -> Passwords.hash("tiny".toCharArray()));
    }
}
