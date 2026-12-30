package store;

import java.sql.*;
import java.util.*;
import static store.Database.*;

public final class Accounts {
    public record User(long id, String name, boolean admin, boolean active) {}
    private final Database db;
    public Accounts(Database db) { this.db = db; }

    private static User user(ResultSet r) throws SQLException {
        return new User(r.getLong("id"), r.getString("username"),
                "ADMIN".equals(r.getString("role")), r.getBoolean("active"));
    }

    public boolean needsOwner() throws SQLException {
        return db.transaction(c -> query(c, "SELECT id FROM accounts LIMIT 1", r -> r.getLong(1)).isEmpty());
    }

    public User setupOwner(String name, char[] password) throws SQLException {
        return create(name, password, true);
    }

    public User register(String name, char[] password) throws SQLException {
        return create(name, password, false);
    }

    private User create(String name, char[] password, boolean first) throws SQLException {
        try {
            if (!name.matches("[a-zA-Z0-9_.-]{3,32}"))
                throw new IllegalArgumentException("Use 3–32 letters, numbers, dots, dashes or underscores.");
            String hash = Passwords.hash(password);
            return db.transaction(c -> {
                query(c, "SELECT setting_key FROM settings WHERE setting_key='catalog' FOR UPDATE", r -> r.getString(1));
                boolean empty = query(c, "SELECT id FROM accounts LIMIT 1", r -> r.getLong(1)).isEmpty();
                if (first != empty) throw new IllegalArgumentException("Account setup changed. Reopen the app.");
                long id = insert(c, "INSERT INTO accounts(username,password_hash,role) VALUES (?,?,?)",
                        name, hash, first ? "ADMIN" : "CUSTOMER");
                return new User(id, name, first, true);
            });
        } finally { Arrays.fill(password, '\0'); }
    }

    public User login(String name, char[] password) throws SQLException {
        try {
            return db.transaction(c -> query(c, "SELECT * FROM accounts WHERE username=? AND active=1",
                    r -> Passwords.matches(password, r.getString("password_hash")) ? user(r) : null, name)
                    .stream().filter(Objects::nonNull).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Incorrect username or password.")));
        } finally { Arrays.fill(password, '\0'); }
    }

    static void require(Connection c, User actor, boolean admin) throws SQLException {
        User current = query(c, "SELECT id, username, role, active FROM accounts WHERE id=? FOR SHARE",
                Accounts::user, actor.id()).stream().findFirst().orElseThrow();
        if (!current.active() || current.admin() != admin)
            throw new IllegalArgumentException("Account access changed. Sign out and sign in again.");
    }

    public List<User> list(User admin) throws SQLException {
        return db.transaction(c -> {
            require(c, admin, true);
            return query(c, "SELECT id, username, role, active FROM accounts ORDER BY username", Accounts::user);
        });
    }

    public void manage(User admin, User target, boolean promote) throws SQLException {
        db.transaction(c -> {
            require(c, admin, true);
            String change = promote ? "role='ADMIN'" : "active=NOT active";
            int n = update(c, "UPDATE accounts SET " + change + " WHERE id=? AND role='CUSTOMER' AND active=?",
                    target.id(), target.active());
            if (n != 1 || (promote && !target.active()))
                throw new IllegalArgumentException("Select an eligible customer and try again.");
            return null;
        });
    }
}
