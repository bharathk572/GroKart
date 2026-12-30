# TillMint database design

MySQL InnoDB is the source of truth for inventory, accounts and sales. The application opens a JDBC connection per operation and runs database work on a Swing background worker. The [schema](../src/main/resources/schema.sql) uses numeric primary keys, foreign keys, unique names and checks on prices, stock and totals.

```mermaid
erDiagram
    ACCOUNTS ||--o{ ORDERS : places
    ACCOUNTS ||--o{ PRICE_CHANGES : records
    CATEGORIES ||--o{ PRODUCTS : contains
    PRODUCTS ||--o{ PRICE_CHANGES : tracks
    ORDERS ||--|{ ORDER_ITEMS : contains
    PRODUCTS ||--o{ ORDER_ITEMS : identifies
    ACCOUNTS {
        bigint id PK
        varchar username UK
        varchar password_hash
        enum role
        boolean active
    }
    PRODUCTS {
        bigint id PK
        bigint category_id FK
        varchar name UK
        decimal price
        int stock
        bigint revision
        boolean active
    }
    CATEGORIES {
        bigint id PK
        varchar name UK
    }
    ORDERS {
        bigint id PK
        bigint account_id FK
        timestamp placed_at
        varchar coupon
        decimal subtotal
        decimal discount
        decimal total
    }
    ORDER_ITEMS {
        bigint order_id PK,FK
        bigint product_id PK,FK
        varchar product_name
        varchar category_name
        decimal unit_price
        int quantity
        decimal discount
    }
    PRICE_CHANGES {
        bigint id PK
        bigint product_id FK
        bigint changed_by FK
        timestamp changed_at
        decimal old_price
        decimal new_price
    }
```

The separate `settings` table holds the catalog initialization marker. On a new database the app seeds [16 products](../src/main/resources/catalog.sql) once. Restarting the app leaves inventory changes intact. First-account creation locks the marker to serialize setup.

## What happens at checkout

1. [Basket](../src/main/java/store/Basket.java) combines repeated additions by product ID and checks the requested quantity against the displayed stock.
2. [Sales](../src/main/java/store/Sales.java) starts a transaction, confirms the account is an active customer, then locks product rows in ID order with `SELECT ... FOR UPDATE`. A second checkout waits for the first one to finish before checking the remaining stock.
3. The service rejects changed prices, removed items and insufficient stock. A guarded update prevents a negative quantity. Each stock update also increments the product revision so an old admin form cannot overwrite a sale.
4. The order header, item snapshots and stock changes commit together. An exception rolls back the transaction. The UI clears the basket only after success.

## Why save price and category twice?

An order is a historical record. Two apples at ₹50 each with `SAVE10` have ₹100 gross sales, ₹10 discount and ₹90 net sales. If an administrator later raises the price to ₹60 or moves the product to a different category, the original receipt and report must still show ₹90 under Fruits.

The report groups order items by the category captured at checkout. It sums `unit_price * quantity - discount`. Java uses `BigDecimal` and MySQL uses `DECIMAL`. Each line receives the change in the rounded cumulative discount. This keeps line totals consistent with the receipt even when a discount is a fraction of a paise.

## Operational limits

- The desktop application connects to a local database over TLS. Its database user has schema-level access. Treat the Windows account and machine as trusted. For untrusted clients, put authorization and database credentials behind a server API.
- Disabling an account preserves its orders. Archiving a product removes it from the active catalog and reserves its name. Categories with linked products cannot be deleted.
- The application creates tables on a fresh database. Existing schemas would need explicit migration scripts for structural changes.
- The earlier text-file version stored plain-text passwords and lacked item prices at the time of sale. Its files are ignored and never imported automatically. Keep any old records private.
