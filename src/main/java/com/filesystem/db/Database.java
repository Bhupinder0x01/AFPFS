package com.filesystem.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Owns the single JDBC connection to MySQL and creates the tables.
 *
 * The connection is opened lazily on first use. If it cannot be opened (driver jar missing,
 * wrong URL, server down ...) one friendly warning is printed and every database feature quietly
 * switches off - the file manager itself keeps working.
 */
public final class Database {
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    private static final Object LOCK = new Object();
    private static Connection connection;
    private static boolean initialised;
    private static String lastWarning = "";

    private Database() {
    }

    public static boolean isAvailable() {
        synchronized (LOCK) {
            ensureOpen();
            return connection != null;
        }
    }

    /** Runs one piece of JDBC work (auto-commit). Returns {@code fallback} if the database is unavailable or the work fails. */
    public static <T> T execute(SqlWork<T> work, T fallback) {
        synchronized (LOCK) {
            ensureOpen();
            if (connection == null) {
                return fallback;
            }
            try {
                return work.run(connection);
            } catch (SQLException e) {
                warn("Database operation failed: " + e.getMessage());
                return fallback;
            }
        }
    }

    /** Runs several statements as one transaction: all of them are saved, or none. */
    public static <T> T transaction(SqlWork<T> work, T fallback) {
        synchronized (LOCK) {
            ensureOpen();
            if (connection == null) {
                return fallback;
            }
            try {
                connection.setAutoCommit(false);
                try {
                    T result = work.run(connection);
                    connection.commit();
                    return result;
                } catch (SQLException | RuntimeException e) {
                    try {
                        connection.rollback();
                    } catch (SQLException ignored) {
                        // nothing more we can do
                    }
                    throw e;
                } finally {
                    connection.setAutoCommit(true);
                }
            } catch (SQLException | RuntimeException e) {
                warn("Database transaction failed: " + e.getMessage());
                return fallback;
            }
        }
    }

    public static void warn(String message) {
        synchronized (LOCK) {
            if (!message.equals(lastWarning)) {
                lastWarning = message;
                System.err.println("[AFPFS-DB] " + message);
            }
        }
    }

    public static void close() {
        synchronized (LOCK) {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException ignored) {
                    // closing on exit, nothing to report
                }
                connection = null;
            }
        }
    }

    // ------------------------------------------------------------------ internals

    private static void ensureOpen() {
        if (initialised) {
            return;
        }
        initialised = true;

        DbConfig config = DbConfig.load();
        Connection opened = null;
        try {
            opened = DriverManager.getConnection(config.url(), config.user(), config.password());
            createSchema(opened);
            connection = opened;
            Runtime.getRuntime().addShutdownHook(new Thread(Database::close));
        } catch (SQLException | RuntimeException | LinkageError e) {
            if (opened != null) {
                try {
                    opened.close();
                } catch (SQLException ignored) {
                    // already failing
                }
            }
            String reason = String.valueOf(e.getMessage());
            String hint = hintFor(e, reason);
            warn("Database unavailable (" + reason + ")." + hint
                    + " Logs, versions, trash and saved settings are turned off; everything else works normally.");
        }
    }

    /** A short, human hint for the most common reasons the MySQL connection fails. */
    private static String hintFor(Throwable e, String reason) {
        if (e instanceof LinkageError || reason.contains("No suitable driver")) {
            return " The MySQL JDBC driver is missing: run ./get-driver.sh (it puts the Connector/J jar in lib/).";
        }
        if (e instanceof SQLException sql) {
            if (sql.getErrorCode() == 1045) {
                return " Wrong MySQL user or password: edit db.user / db.password in afpfs-db.properties.";
            }
            if (sql.getSQLState() != null && sql.getSQLState().startsWith("08")) {
                return " Is the MySQL server running? Start it (MySQL Workbench > Server Status, or System Settings > MySQL)"
                        + " and check db.url in afpfs-db.properties.";
            }
        }
        return "";
    }

    private static void createSchema(Connection c) throws SQLException {
        String id = "BIGINT AUTO_INCREMENT PRIMARY KEY";
        String blob = "LONGBLOB";
        // Paths are case-sensitive in AFPFS, so the path columns use a binary collation
        // (MySQL's default collation would treat Notes.txt and notes.txt as the same file).
        String pathType = "CHARACTER SET utf8mb4 COLLATE utf8mb4_bin";
        String table = " ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

        List<String> tables = List.of(
                // one table for everything that happened: commands, file changes, imports, exports, errors
                "CREATE TABLE IF NOT EXISTS logs ("
                        + "id " + id + ", "
                        + "ts BIGINT NOT NULL, "
                        + "mode VARCHAR(10), "
                        + "source VARCHAR(8), "
                        + "action VARCHAR(32) NOT NULL, "
                        + "path VARCHAR(1000) " + pathType + ", "
                        + "status VARCHAR(6) NOT NULL, "
                        + "message VARCHAR(2000))" + table,

                // older contents of overwritten files
                "CREATE TABLE IF NOT EXISTS versions ("
                        + "id " + id + ", "
                        + "mode VARCHAR(10) NOT NULL, "
                        + "path VARCHAR(500) " + pathType + " NOT NULL, "
                        + "version_no INT NOT NULL, "
                        + "content " + blob + ", "
                        + "size BIGINT NOT NULL, "
                        + "saved_at BIGINT NOT NULL, "
                        + "INDEX idx_versions_lookup (mode, path, version_no))" + table,

                // simple key/value store for remembered settings
                "CREATE TABLE IF NOT EXISTS settings ("
                        + "setting_key VARCHAR(100) PRIMARY KEY, "
                        + "setting_value VARCHAR(1000))" + table,

                // the recycle bin: one row per deleted file or folder (a deleted folder becomes several rows)
                "CREATE TABLE IF NOT EXISTS trash ("
                        + "id " + id + ", "
                        + "batch_id VARCHAR(36) NOT NULL, "
                        + "mode VARCHAR(10) NOT NULL, "
                        + "original_path VARCHAR(500) " + pathType + " NOT NULL, "
                        + "name VARCHAR(255), "
                        + "is_dir BOOLEAN NOT NULL, "
                        + "is_root BOOLEAN NOT NULL, "
                        + "content " + blob + ", "
                        + "size BIGINT NOT NULL, "
                        + "deleted_at BIGINT NOT NULL, "
                        + "INDEX idx_trash_batch (batch_id))" + table);

        try (Statement st = c.createStatement()) {
            for (String sql : tables) {
                st.executeUpdate(sql);
            }
        }
    }
}
