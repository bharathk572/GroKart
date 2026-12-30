package store;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import static store.Accounts.*;
import static store.Basket.*;
import static store.Catalog.*;

@EnabledIfEnvironmentVariable(named="GROCERY_TEST_NAME", matches=".+_test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MySqlTest {
    private Database db;
    private Accounts accounts;
    private Catalog catalog;
    private Sales sales;
    private User owner, customer;

    private char[] password() { return "test-only passphrase".toCharArray(); }
    private Product product(String name) throws SQLException {
        return catalog.load().products().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
    }

    @BeforeAll void setup() throws Exception {
        db = new Database("GROCERY_TEST_");
        accounts = new Accounts(db);
        catalog = new Catalog(db);
        sales = new Sales(db);
        db.initialize();
        db.initialize();
        assertEquals(16, catalog.load().products().size());
        assertTrue(accounts.needsOwner(), "Tests require a fresh schema.");
        owner = accounts.setupOwner("owner", password());
        customer = accounts.register("shopper", password());
    }

    @Test void rolesAreCheckedOnEachOperation() throws Exception {
        assertFalse(accounts.needsOwner());
        assertThrows(IllegalArgumentException.class, () -> accounts.setupOwner("other", password()));
        assertFalse(customer.admin());
        assertEquals(customer, accounts.login("shopper", password()));
        assertThrows(IllegalArgumentException.class, () -> accounts.login("shopper", "invalid".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> accounts.list(customer));
        assertThrows(IllegalArgumentException.class, () -> catalog.category(customer, null, "Restricted"));
        assertThrows(IllegalArgumentException.class, () -> sales.report(customer));
        User second = accounts.register("another", password());
        accounts.manage(owner, second, false);
        assertThrows(IllegalArgumentException.class, () -> accounts.login("another", password()));
        assertThrows(IllegalArgumentException.class, () -> sales.orders(second));
        User disabled = accounts.list(owner).stream().filter(u -> u.id() == second.id()).findFirst().orElseThrow();
        accounts.manage(owner, disabled, false);
        accounts.manage(owner, second, true);
        assertTrue(accounts.login("another", password()).admin());
    }

    @Test void discountedRevenueSurvivesCatalogEdits() throws Exception {
        Product apple = product("Apple");
        long id = sales.checkout(customer, List.of(new Line(apple, 2)), Coupon.SAVE10);
        assertEquals(22, product("Apple").stock());
        assertThrows(IllegalArgumentException.class, () ->
                catalog.save(owner, apple, "Apple", apple.category(), apple.price(), 24));
        catalog.save(owner, product("Apple"), "Apple", apple.category(), new BigDecimal("60"), 22);
        assertThrows(IllegalArgumentException.class, () ->
                sales.checkout(customer, List.of(new Line(apple, 1)), Coupon.NONE));
        assertEquals(1, catalog.prices(owner).size());
        catalog.archive(owner, product("Apple"));
        var fruits = sales.report(owner).stream().filter(s -> s.category().equals("Fruits")).findFirst().orElseThrow();
        assertEquals(new BigDecimal("90.00"), fruits.net());
        var receipt = sales.orders(customer).stream().filter(r -> r.id() == id).findFirst().orElseThrow();
        assertEquals(fruits.net(), receipt.quote().total());
        assertEquals(new BigDecimal("50.00"), receipt.items().get(0).price());
        assertEquals(fruits.net(), receipt.items().get(0).net());
    }

    @Test void onlyOneBuyerCanClaimLastUnit() throws Exception {
        var tea = product("Green Tea");
        catalog.save(owner, tea, tea.name(), tea.category(), tea.price(), 1);
        var last = List.of(new Line(product("Green Tea"), 1));
        User other = accounts.register("secondbuyer", password());
        var gate = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (User buyer : List.of(other, customer)) results.add(pool.submit(() -> {
                gate.await(10, TimeUnit.SECONDS);
                try { sales.checkout(buyer, last, Coupon.NONE); return true; }
                catch (IllegalArgumentException e) { return false; }
            }));
            assertNotEquals(results.get(0).get(30, TimeUnit.SECONDS), results.get(1).get(30, TimeUnit.SECONDS));
            assertEquals(0, product("Green Tea").stock());
        } finally { pool.shutdownNow(); }
    }

    @Test void rejectedBasketLeavesNoPartialSale() throws Exception {
        Product carrot = product("Carrot"), milk = product("Milk");
        catalog.save(owner, milk, milk.name(), milk.category(), milk.price(), 0);
        int count = sales.orders(customer).size();
        assertThrows(IllegalArgumentException.class, () -> sales.checkout(customer,
                List.of(new Line(carrot, 1), new Line(milk, 1)), Coupon.NONE));
        assertEquals(carrot.stock(), product("Carrot").stock());
        assertEquals(count, sales.orders(customer).size());
    }

    @Test void failedWriteRollsBack() throws Exception {
        assertThrows(SQLException.class, () -> db.transaction(c -> {
            Database.update(c, "UPDATE products SET stock=0 WHERE name='Banana'");
            throw new SQLException("simulated failure");
        }));
        assertEquals(36, product("Banana").stock());
    }

    @Test void fractionalDiscountReconcilesAcrossCategories() throws Exception {
        Product oats = product("Rolled Oats"), bun = product("Fruit Bun");
        for (Product p : List.of(oats, bun))
            catalog.save(owner, p, p.name(), p.category(), new BigDecimal("0.05"), 10);
        long id = sales.checkout(customer, List.of(new Line(product(oats.name()), 1), new Line(product(bun.name()), 1)), Coupon.SAVE10);
        var receipt = sales.orders(customer).stream().filter(r -> r.id() == id).findFirst().orElseThrow();
        assertEquals(new BigDecimal("0.09"), receipt.quote().total());
        BigDecimal sum = sales.report(owner).stream().filter(s -> Set.of("Bakery", "Grains").contains(s.category()))
                .map(Sales.Summary::net).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(receipt.quote().total(), sum);
    }
}
