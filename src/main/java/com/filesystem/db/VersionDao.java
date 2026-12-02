package com.filesystem.db;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Table: versions. Older contents of overwritten files, newest 10 per file. */
public final class VersionDao {
    public static final int MAX_VERSIONS_PER_FILE = 10;

    private VersionDao() {
    }

    /**
     * Stores {@code content} as the next version of the file.
     * Returns false when nothing was saved (same content as the latest version, or a database problem).
     */
    public static boolean save(String mode, String path, byte[] content) {
        return Database.transaction(c -> {
            int latestNo = 0;
            byte[] latest = null;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT version_no, content FROM versions WHERE mode = ? AND path = ? "
                            + "ORDER BY version_no DESC LIMIT 1")) {
                ps.setString(1, mode);
                ps.setString(2, path);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        latestNo = rs.getInt(1);
                        latest = rs.getBytes(2);
                    }
                }
            }
            if (latest != null && Arrays.equals(latest, content)) {
                return false;
            }

            int newNo = latestNo + 1;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO versions (mode, path, version_no, content, size, saved_at) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, mode);
                ps.setString(2, path);
                ps.setInt(3, newNo);
                ps.setBytes(4, content);
                ps.setLong(5, content.length);
                ps.setLong(6, System.currentTimeMillis());
                ps.executeUpdate();
            }

            // keep only the newest MAX_VERSIONS_PER_FILE
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM versions WHERE mode = ? AND path = ? AND version_no <= ?")) {
                ps.setString(1, mode);
                ps.setString(2, path);
                ps.setInt(3, newNo - MAX_VERSIONS_PER_FILE);
                ps.executeUpdate();
            }
            return true;
        }, false);
    }

    /** Newest first. */
    public static List<VersionInfo> list(String mode, String path) {
        return Database.execute(c -> {
            List<VersionInfo> result = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT version_no, saved_at, size FROM versions WHERE mode = ? AND path = ? "
                            + "ORDER BY version_no DESC")) {
                ps.setString(1, mode);
                ps.setString(2, path);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new VersionInfo(rs.getInt(1), rs.getLong(2), rs.getLong(3)));
                    }
                }
            }
            return result;
        }, new ArrayList<>());
    }

    /** The stored bytes of one version, or null if there is no such version. */
    public static byte[] content(String mode, String path, int versionNo) {
        return Database.execute(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT content FROM versions WHERE mode = ? AND path = ? AND version_no = ?")) {
                ps.setString(1, mode);
                ps.setString(2, path);
                ps.setInt(3, versionNo);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getBytes(1) : null;
                }
            }
        }, null);
    }

    /**
     * A file (or folder) was moved/renamed: its saved versions follow it, so 'restore' keeps working.
     * Version numbers are shifted past any versions already stored under the new name.
     */
    public static void rename(String mode, String oldPath, String newPath) {
        Database.transaction(c -> {
            record Row(long id, String path, int no) {
            }
            List<Row> rows = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, path, version_no FROM versions WHERE mode = ? AND path LIKE ?")) {
                ps.setString(1, mode);
                ps.setString(2, oldPath + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String p = rs.getString(2);
                        boolean same = p.equals(oldPath);
                        boolean inside = p.startsWith(oldPath + "/") || p.startsWith(oldPath + "\\");
                        if (same || inside) {
                            rows.add(new Row(rs.getLong(1), p, rs.getInt(3)));
                        }
                    }
                }
            }

            Map<String, Integer> destMax = new HashMap<>();
            for (Row row : rows) {
                String target = newPath + row.path().substring(oldPath.length());
                if (target.equals(row.path())) {
                    continue;
                }
                int offset = destMax.computeIfAbsent(target, t -> maxVersionNo(c, mode, t));
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE versions SET path = ?, version_no = ? WHERE id = ?")) {
                    ps.setString(1, target);
                    ps.setInt(2, row.no() + offset);
                    ps.setLong(3, row.id());
                    ps.executeUpdate();
                }
            }
            return null;
        }, null);
    }

    private static int maxVersionNo(java.sql.Connection c, String mode, String path) {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT MAX(version_no) FROM versions WHERE mode = ? AND path = ?")) {
            ps.setString(1, mode);
            ps.setString(2, path);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }
}
