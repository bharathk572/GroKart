# Grocery Store Management System

[![Java build](https://github.com/bharathk572/Grocery-Store-Management-System/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/bharathk572/Grocery-Store-Management-System/actions/workflows/build.yml)

A Java Swing desktop app for managing a grocery store and shopping from the same inventory. Customers can filter products, apply a coupon and review past orders. Each checkout updates the stock visible to the administrator.

The app runs offline with a JDK and local text files. Prices are in Indian rupees (₹).

![Customer catalog with search, category and maximum price filters, stock levels and checkout controls](docs/images/customer.png)

<details>
<summary>View the administrator panel after a two-apple purchase</summary>

![Administrator inventory with 22 apples remaining and controls for products, categories, users and sales reports](docs/images/inventory.png)

Administrators can edit the catalog, manage categories, promote or delete users and view sales by category. Price changes are logged locally. Low-stock warnings cover products with one to four units left.

</details>

## Run locally

Use **JDK 17 or 21** on a computer with a graphical desktop. No external libraries or database setup are required.

```sh
git clone https://github.com/bharathk572/Grocery-Store-Management-System.git
cd Grocery-Store-Management-System
javac -encoding UTF-8 --release 17 -d out billing/*.java product/*.java storage/*.java ui/*.java user/*.java
```

**First run only** — copy the [sample catalog](sample-data/) into the project root for 16 products across six categories. Skip this step if you already have store data, since copying replaces the current inventory.

| Shell | Command |
| --- | --- |
| Windows PowerShell | `Copy-Item sample-data/*.txt .` |
| macOS or Linux | `cp sample-data/*.txt .` |

Launch from the project root each time so the app finds the same files.

```sh
java -cp out ui.MainFrame
```

## Try a checkout

> Use fictional accounts and a throwaway password. This educational demo stores passwords in plain text and allows users to select their own role. Checkout simulates payment.

1. Select **Register**, choose **CUSTOMER**, then log in.
2. Select **Apple**, click **Add to Cart** and enter **2**.
3. Open **View/Checkout Cart** and enter `SAVE10`. Two apples at ₹50 each come to **₹90** after the 10% discount.
4. Confirm the purchase and open **View Orders** to see the saved total.
5. Log out and sign in with the built-in demo account (`admin` / `admin123`). Apple stock should have fallen from **24 to 22**.

The other coupon codes are `BULK5` (5%) and `FESTIVE20` (20%). Checkout accepts one code per order.

## How it works

| Package | Responsibility |
| --- | --- |
| [`ui`](ui/MainFrame.java) | Swing screens, catalog filters, checkout and stock alerts |
| [`user`](user/) | Registration, login and the administrator and customer roles |
| [`product`](product/) | Product details, categories, stock and price changes |
| [`billing`](billing/) | Basket quantities, discount policies and order records |
| [`storage`](storage/FileStorage.java) | Catalog files, order history, price logs and category reports |

The app reads and writes files in its working directory. Git ignores the working catalog (`products.txt`, `categories.txt`), accounts (`users.txt`), order logs (`orders.txt`, `orders_<username>.txt`) and price changes (`price_history.txt`). The starter files in `sample-data/` stay unchanged when the app runs from the project root.

**Known limits** — repeated additions to the cart can exceed available stock. Category reports use current catalog prices and omit coupon discounts. For the amount paid, check the saved order total.

Built by [Bharath K](https://github.com/bharathk572).
