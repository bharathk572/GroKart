# Grocery Store Management System

[![Java build](https://github.com/bharathk572/Grocery-Store-Management-System/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/bharathk572/Grocery-Store-Management-System/actions/workflows/build.yml)

A Java desktop app for grocery shopping and store management. Customers build a basket, apply coupons and review itemized receipts. Administrators manage stock, review price changes and track sales after discounts.

**Java 17 · Swing / FlatLaf · MySQL 8 · JDBC · Maven · JUnit 5**

![Customer checkout showing four products, a 10% discount and a final total of ₹382.50](docs/images/customer.png)

[Run locally](#run-locally) · [Try a checkout](#try-a-checkout) · [Database diagram](docs/database.md) · [Tests](#tests)

## What the app handles

| Workflow | Implementation |
| --- | --- |
| Inventory | Manage categories and products, flag low stock, archive products and audit price changes. A revision check prevents stale edits from overwriting a sale. |
| Checkout | Search and filter by category or price, add quantities, remove items and choose one coupon. Payment is simulated. |
| Concurrent orders | A MySQL transaction locks and rechecks each item before saving the order and updating stock. Two shoppers cannot buy the same last unit. |
| Reporting | Each receipt captures the sale-time product, category, price and discount. Later price changes leave past revenue intact. |
| Access | The first launch sets up one administrator. Customer registration has no role selector. Administrators can promote customers or disable access. Passwords use Argon2id with independent salts. |

<details>
<summary>Inventory and low-stock indicators</summary>

![Administrator inventory with stock value, low-stock counts, product search and editing controls](docs/images/inventory.png)

</details>

<details>
<summary>Category sales after the checkout shown above</summary>

![Sales report with ₹425 gross, ₹42.50 in discounts and ₹382.50 net across four categories](docs/images/sales.png)

</details>

## Run locally

Install a **JDK 17 or 21**, **Maven 3.9+** and **MySQL Server 8.0.16+ or 8.4**. Use a graphical desktop. Maven downloads the Java libraries on the first build.

```sh
git clone https://github.com/bharathk572/Grocery-Store-Management-System.git
cd Grocery-Store-Management-System
```

### Windows quick start

Double-click **`run.cmd`** or run it from PowerShell.

```powershell
.\run.cmd
```

The launcher builds the project on first use and reuses the JAR until the sources or Maven configuration change. It uses the installed MySQL binaries to start a separate instance on `127.0.0.1:33316` with its own database and application user. The existing Windows MySQL service keeps its own port, users and databases.

- Set `MYSQL_BIN` to your MySQL Server `bin` folder if it is outside the standard installation directory.
- Data and generated connection credentials live in `%LOCALAPPDATA%\GroceryStore\mysql-v1` under your Windows account. Keep this folder private.
- Closing the app leaves the database running. Use `.\run.cmd stop` to stop the project instance. Launching again reuses its data.

### Use your own local MySQL server

For macOS, Linux or an existing Windows server, run the following once in a MySQL administrator session. Replace the placeholder with a unique password. Use an empty database.

```sql
CREATE DATABASE grocery_store CHARACTER SET utf8mb4;
CREATE USER 'grocery_app'@'localhost' IDENTIFIED BY '<unique password>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES
    ON grocery_store.* TO 'grocery_app'@'localhost';
```

Set the connection environment variables in the shell where you launch the app. The following example uses Bash. MySQL must accept TLS connections on loopback.

```bash
export GROCERY_DB_NAME=grocery_store GROCERY_DB_USER=grocery_app GROCERY_DB_PORT=3306
read -rsp 'Database password: ' GROCERY_DB_PASSWORD
export GROCERY_DB_PASSWORD
mvn -B package
java -jar target/grocery-store.jar
```

Keep `target/lib/` beside the JAR. The app creates its tables and seeds 16 products across six categories on first use. Legacy text files are ignored. Accounts and historical sales from the original version are not imported.

## Try a checkout

1. On first launch, create your administrator with a 3–32 character username and a 10–128 character password. Sign out and choose **Register as a customer**.
2. Select **Apple**, set quantity to **2**, then choose **Add to basket**. Apply **SAVE10** and confirm checkout. **My orders → View receipt** should show ₹100 gross, ₹10 discount and ₹90 total.
3. Sign back in as administrator. Apple stock should be **22**. Change the unit price from ₹50 to ₹60 and check **Price history**.
4. Open **Sales report**. The original sale still contributes **₹90** to Fruits.

Other coupons are `BULK5` (5%) and `FESTIVE20` (20%).

## Project structure

- [Swing screens and controllers](src/main/java/store/ui/) handle navigation, forms and background requests.
- [Accounts](src/main/java/store/Accounts.java), [Catalog](src/main/java/store/Catalog.java), [Basket](src/main/java/store/Basket.java) and [Sales](src/main/java/store/Sales.java) implement the store rules.
- [Database](src/main/java/store/Database.java) manages JDBC connections and transaction boundaries. See the [schema](src/main/resources/schema.sql) and [design notes](docs/database.md) for locking, rounding and data relationships.

## Tests

`mvn clean verify` runs the unit tests and packages the app. The [MySQL tests](src/test/java/store/MySqlTest.java) require a **fresh, disposable** database with a name ending in `_test`. Set `GROCERY_TEST_NAME`, `GROCERY_TEST_USER`, `GROCERY_TEST_PASSWORD` and `GROCERY_TEST_PORT` to enable them. Tests insert data and expect a fresh schema on every run.

[GitHub Actions](.github/workflows/build.yml) provisions a MySQL service for each Java version. The suite covers password hashing, permissions, repeated basket additions, rollback, concurrent checkout, price changes and discount rounding.

This is a local desktop project for a trusted machine. It connects directly to MySQL and does not process real payments.

Built by [Bharath K](https://github.com/bharathk572).
