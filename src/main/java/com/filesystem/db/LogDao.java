package com.filesystem.db;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** Table: logs. One row per command, import, export or failure. */
public final class LogDao {
    public static final String OK = "OK";
    public static final String FAIL = "FAIL";

    private LogDao() {
    }

    public static void add(String mode, String source, String action, String path, boolean ok, String message) {
        Database.execute(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO logs (ts, mode, source, action, path, status, message) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, System.currentTimeMillis());
                ps.setString(2, mode);
                ps.setString(3, source);
                ps.setString(4, cut(action, 32));
                ps.setString(5, cut(path, 1000));
                ps.setString(6, ok ? OK : FAIL);
                ps.setString(7, cut(message, 2000));
                ps.executeUpdate();
            }
            return null;
        }, null);
    }

    /** Newest {@code limit} rows matching the filters, returned oldest-first so they read like a log. */
    public static List<LogEntry> query(int limit, boolean errorsOnly, String path, Collection<String> actions) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, ts, mode, source, action, path, status, message FROM logs WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (errorsOnly) {
            sql.append(" AND status = 'FAIL'");
        }
        if (path != null) {
            sql.append(" AND path = ?");
            params.add(path);
        }
        if (actions != null && !actions.isEmpty()) {
            sql.append(" AND action IN (");
            sql.append(String.join(", ", Collections.nCopies(actions.size(), "?")));
            sql.append(")");
            params.addAll(actions);
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        params.add(limit);

        List<LogEntry> rows = Database.execute(c -> {
            List<LogEntry> result = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new LogEntry(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                                rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8)));
                    }
                }
            }
            return result;
        }, new ArrayList<>());
        Collections.reverse(rows);
        return rows;
    }

    public static int clear() {
        return Database.execute(c -> {
            try (Statement st = c.createStatement()) {
                return st.executeUpdate("DELETE FROM logs");
            }
        }, 0);
    }

    private static String cut(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}
