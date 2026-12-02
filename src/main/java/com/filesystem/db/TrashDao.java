package com.filesystem.db;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Table: trash (the recycle bin).
 * A deleted file is one row. A deleted folder is one row per item inside it, all sharing a batch id;
 * the folder's own row is the "root" and is what the user sees and restores.
 */
public final class TrashDao {
    /** One item to put in the bin. {@code size} of a root folder row is the total size of everything inside. */
    public record Row(String path, String name, boolean dir, boolean root, byte[] content, long size) {
    }

    /** What 'trash' lists: one entry per deleted top-level item. */
    public record Item(long id, String batchId, String path, boolean dir, long size, long deletedAt) {
    }

    private TrashDao() {
    }

    /** Saves all rows as one batch (in the order given: parents before children). Returns the batch id, or null on failure. */
    public static String insertBatch(String mode, List<Row> rows) {
        String batch = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();
        boolean ok = Database.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO trash (batch_id, mode, original_path, name, is_dir, is_root, content, size, deleted_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                for (Row row : rows) {
                    ps.setString(1, batch);
                    ps.setString(2, mode);
                    ps.setString(3, row.path());
                    ps.setString(4, row.name());
                    ps.setBoolean(5, row.dir());
                    ps.setBoolean(6, row.root());
                    ps.setBytes(7, row.content());
                    ps.setLong(8, row.size());
                    ps.setLong(9, now);
                    ps.executeUpdate();
                }
            }
            return true;
        }, false);
        return ok ? batch : null;
    }

    public static List<Item> listRoots(String mode) {
        return Database.execute(c -> {
            List<Item> result = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, batch_id, original_path, is_dir, size, deleted_at FROM trash "
                            + "WHERE mode = ? AND is_root = ? ORDER BY id")) {
                ps.setString(1, mode);
                ps.setBoolean(2, true);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(toItem(rs));
                    }
                }
            }
            return result;
        }, new ArrayList<>());
    }

    public static Item findRoot(String mode, long id) {
        return Database.execute(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, batch_id, original_path, is_dir, size, deleted_at FROM trash "
                            + "WHERE mode = ? AND is_root = ? AND id = ?")) {
                ps.setString(1, mode);
                ps.setBoolean(2, true);
                ps.setLong(3, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? toItem(rs) : null;
                }
            }
        }, null);
    }

    /** All rows of a batch, parents before children. */
    public static List<Row> rows(String batchId) {
        return Database.execute(c -> {
            List<Row> result = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT original_path, name, is_dir, is_root, content, size FROM trash "
                            + "WHERE batch_id = ? ORDER BY id")) {
                ps.setString(1, batchId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new Row(rs.getString(1), rs.getString(2), rs.getBoolean(3),
                                rs.getBoolean(4), rs.getBytes(5), rs.getLong(6)));
                    }
                }
            }
            return result;
        }, new ArrayList<>());
    }

    public static void deleteBatch(String batchId) {
        Database.execute(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM trash WHERE batch_id = ?")) {
                ps.setString(1, batchId);
                ps.executeUpdate();
            }
            return null;
        }, null);
    }

    /** Empties the bin for one mode. Returns how many top-level items were removed. */
    public static int empty(String mode) {
        return Database.transaction(c -> {
            int roots = 0;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM trash WHERE mode = ? AND is_root = ?")) {
                ps.setString(1, mode);
                ps.setBoolean(2, true);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        roots = rs.getInt(1);
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM trash WHERE mode = ?")) {
                ps.setString(1, mode);
                ps.executeUpdate();
            }
            return roots;
        }, 0);
    }

    private static Item toItem(ResultSet rs) throws java.sql.SQLException {
        return new Item(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4),
                rs.getLong(5), rs.getLong(6));
    }
}
