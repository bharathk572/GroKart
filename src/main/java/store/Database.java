package store;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

public final class Database {
    private final String url, user, password;

    public Database(String prefix) {
        String db = env(prefix + "NAME");
        String port = System.getenv().getOrDefault(prefix + "PORT", "3306");
        if (!db.matches("[A-Za-z0-9_]+") || !port.matches("[0-9]{1,5}"))
            throw new IllegalArgumentException("Invalid database name or port.");
        url = "jdbc:mysql://127.0.0.1:" + port + "/" + db
                + "?sslMode=REQUIRED&connectTimeout=5000&socketTimeout=20000&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true";
        user = env(prefix + "USER");
        password = env(prefix + "PASSWORD");
    }

    private static String env(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Set " + key + " before launching.");
        return value;
    }

    interface Work<T> { T run(Connection c) throws SQLException; }
    interface Mapper<T> { T map(ResultSet rs) throws SQLException; }

    <T> T transaction(Work<T> work) throws SQLException {
        try (Connection c = DriverManager.getConnection(url, user, password)) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException suppressed) { e.addSuppressed(suppressed); }
                throw e;
            }
        }
    }

    public void initialize() throws SQLException {
        transaction(c -> {
            script(c, "/schema.sql");
            // The unique marker serializes first launch. DDL above auto-commits in MySQL.
            int created = update(c, "INSERT IGNORE INTO settings VALUES ('catalog','1')");
            if (created == 1 && query(c, "SELECT id FROM categories LIMIT 1", r -> r.getLong(1)).isEmpty())
                script(c, "/catalog.sql");
            return null;
        });
    }

    private static void script(Connection c, String path) throws SQLException {
        try (InputStream in = Objects.requireNonNull(Database.class.getResourceAsStream(path))) {
            for (String sql : new String(in.readAllBytes(), StandardCharsets.UTF_8).split(";"))
                if (!sql.isBlank()) update(c, sql);
        } catch (IOException e) { throw new SQLException("Cannot read " + path, e); }
    }

    static <T> List<T> query(Connection c, String sql, Mapper<T> mapper, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (rs.next()) rows.add(mapper.map(rs));
                return rows;
            }
        }
    }

    static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            return ps.executeUpdate();
        }
    }

    static long insert(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, args);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Missing generated ID.");
                return keys.getLong(1);
            }
        }
    }

    private static void bind(PreparedStatement ps, Object[] args) throws SQLException {
        for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
    }
}
