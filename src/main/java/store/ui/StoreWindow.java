package store.ui;

import store.*;
import store.Accounts.User;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.sql.SQLException;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import static store.ui.Views.*;

public final class StoreWindow extends JFrame {
    final Accounts accounts;
    final Catalog catalog;
    final Sales sales;
    final Basket basket = new Basket();
    private final Database db;
    private boolean busy;
    User user;
    Basket.Coupon selectedCoupon = Basket.Coupon.NONE;
    private final JLabel status = label("Ready", 12, SUB, false);

    public StoreWindow(Database db) {
        super(APP_NAME);
        setIconImages(java.util.List.of(icon(16), icon(32), icon(48), icon(64), icon(128)));
        theme();
        this.db = db;
        // Keep the current form stable while a background request is in flight.
        getGlassPane().addMouseListener(new java.awt.event.MouseAdapter() {});
        getGlassPane().setFocusTraversalKeysEnabled(false);
        getGlassPane().setFocusable(true);
        accounts = new Accounts(db);
        catalog = new Catalog(db);
        sales = new Sales(db);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        Dimension screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().getSize();
        setMinimumSize(new Dimension(Math.min(1030, screen.width), Math.min(640, screen.height)));
        setSize(Math.min(1240, screen.width), Math.min(795, screen.height));
        setLocationRelativeTo(null);
    }

    public void open() {
        setContentPane(label("    Connecting to MySQL…", 18, SUB, false));
        setVisible(true);
        run(() -> { db.initialize(); return accounts.needsOwner(); }, first -> auth(first, false));
    }

    <T> void run(Callable<T> task, Consumer<T> success) {
        if (busy) return;
        busy = true;
        getGlassPane().setVisible(true);
        getGlassPane().requestFocusInWindow();
        status.setText("Working…");
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<T, Void>() {
            protected T doInBackground() throws Exception { return task.call(); }
            protected void done() {
                busy = false;
                getGlassPane().setVisible(false);
                status.setText("Ready");
                setCursor(Cursor.getDefaultCursor());
                try { success.accept(get()); }
                catch (Exception ex) {
                    Throwable e = ex.getCause() == null ? ex : ex.getCause();
                    String message = "Could not complete the request. Check MySQL and refresh before retrying.";
                    if (e instanceof SQLException sql) {
                        if (sql.getErrorCode() == 1062) message = "That name is already in use.";
                        if (sql.getErrorCode() == 1451) message = "This category still has linked products.";
                        System.err.println("Database error " + sql.getErrorCode() + " (" + sql.getSQLState() + ")");
                    } else if (e instanceof IllegalArgumentException) message = e.getMessage();
                    else e.printStackTrace();
                    error(message);
                    if (getContentPane() instanceof JLabel) dispose();
                }
            }
        }.execute();
    }

    void error(String text) { JOptionPane.showMessageDialog(this, text, APP_NAME, JOptionPane.WARNING_MESSAGE); }
    boolean confirm(String title, Object message) {
        return JOptionPane.showConfirmDialog(this, message, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    void auth(boolean first, boolean register) {
        user = null;
        basket.clear();
        selectedCoupon = Basket.Coupon.NONE;
        JPanel background = new JPanel(new GridBagLayout());
        background.setBackground(NAVY);
        var name = new JTextField(24);
        var pass = new JPasswordField(24);
        String title = first ? "Set up your store" : register ? "Create an account" : "Welcome back";
        String caption = first ? "Create the first administrator account." :
                register ? "Register as a customer." : "Sign in to your account.";
        JButton submit = primary(first ? "Create administrator" : register ? "Create account" : "Sign in", () -> {
            if (busy) return;
            String login = name.getText().strip();
            char[] secret = pass.getPassword();
            pass.setText("");
            run(() -> first ? accounts.setupOwner(login, secret) : register ? accounts.register(login, secret)
                    : accounts.login(login, secret), this::signedIn);
        });
        JPanel form = card(30);
        form.add(stack(17, stack(5, label(title, 25, INK, true), label(caption, 14, SUB, false)),
                field("Username", name), field(first || register ? "Password   ·   10–128 characters" : "Password", pass),
                submit));
        if (!first) form.add(button(register ? "Back to sign in" : "Register as a customer",
                () -> { if (!busy) auth(false, !register); }), BorderLayout.SOUTH);
        background.add(stack(23, brand(), form));
        setContentPane(background);
        getRootPane().setDefaultButton(submit);
        revalidate();
        repaint();
        name.requestFocusInWindow();
    }

    void signedIn(User account) {
        user = account;
        getRootPane().setDefaultButton(null);
        if (user.admin()) new AdminPages(this).inventory();
        else new Shop(this).catalog();
    }

    void page(String title, String subtitle, JComponent content, JComponent controls) {
        JPanel root = panel(0);
        root.setOpaque(true);
        root.setBackground(BG);
        JPanel rail = panel(12);
        rail.setOpaque(true);
        rail.setBackground(NAVY);
        rail.setBorder(new EmptyBorder(28, 16, 22, 16));
        rail.setPreferredSize(new Dimension(208, 0));
        String[] names;
        Runnable[] actions;
        if (user.admin()) {
            AdminPages admin = new AdminPages(this);
            names = new String[]{"Inventory", "Categories", "Accounts", "Sales report", "Price history"};
            actions = new Runnable[]{admin::inventory, admin::categories, admin::accounts, admin::report, admin::prices};
        } else {
            names = new String[]{"Shop", "My orders"};
            actions = new Runnable[]{() -> new Shop(this).catalog(), () -> new Shop(this).orders()};
        }
        JPanel menu = new JPanel(new GridLayout(names.length, 1, 0, 6));
        menu.setOpaque(false);
        for (int i = 0; i < names.length; i++) {
            boolean active = title.equals(names[i]);
            JButton link = button(names[i], actions[i]);
            link.setHorizontalAlignment(SwingConstants.LEFT);
            link.setFont(FONT.deriveFont(Font.BOLD, 14f));
            link.setPreferredSize(new Dimension(165, 41));
            link.putClientProperty("JButton.buttonType", "borderless");
            link.setBackground(active ? new Color(0x27505B) : NAVY);
            link.setForeground(active ? MINT : new Color(0xDDE8EC));
            menu.add(link);
        }
        rail.add(stack(30, brand(), stack(12, label(user.admin() ? "MANAGEMENT" : "CUSTOMER", 11, MINT, true), menu)),
                BorderLayout.NORTH);
        rail.add(stack(9, label(user.name(), 14, PAPER, true),
                label(user.admin() ? "Administrator" : "Customer", 12, MINT, false),
                button("Sign out", () -> { if (!busy) auth(false, false); })), BorderLayout.SOUTH);
        root.add(rail, BorderLayout.WEST);

        JPanel body = panel(18);
        body.setBorder(new EmptyBorder(24, 24, 10, 24));
        body.add(pair(stack(4, label(title, 28, INK, true), label(subtitle, 13, SUB, false)), controls), BorderLayout.NORTH);
        body.add(content);
        body.add(status, BorderLayout.SOUTH);
        root.add(body);
        setContentPane(root);
        revalidate();
        repaint();
    }
}
