package com.filesystem.db;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Table: settings. Small key/value store for things AFPFS remembers between runs. */
public final class SettingsDao {
    public static final String MODE = "mode";
    public static final String SHOW_HIDDEN = "show_hidden";
    public static final String LAST_DIR_PREFIX = "last_dir.";

    /** Every key the 'config' command accepts, with a short description. */
    public static final Map<String, String> KNOWN_KEYS = new LinkedHashMap<>();

    static {
        KNOWN_KEYS.put(MODE, "storage used at start-up: vfs or local");
        KNOWN_KEYS.put(LAST_DIR_PREFIX + "vfs", "last folder in virtual storage");
        KNOWN_KEYS.put(LAST_DIR_PREFIX + "local", "last folder in local storage");
        KNOWN_KEYS.put(SHOW_HIDDEN, "show hidden files (true/false)");
    }

    private SettingsDao() {
    }

    /** Returns an error message if the value is not allowed for the key, otherwise null. */
    public static String validate(String key, String value) {
        if (!KNOWN_KEYS.containsKey(key)) {
            return "Unknown setting '" + key + "'. Known settings: " + String.join(", ", KNOWN_KEYS.keySet());
        }
        switch (key) {
            case MODE:
                if (!value.equals("vfs") && !value.equals("local")) {
                    return "mode must be 'vfs' or 'local'";
                }
                break;
            case SHOW_HIDDEN:
                if (!value.equals("true") && !value.equals("false")) {
                    return "show_hidden must be 'true' or 'false'";
                }
                break;
            default:
                break;
        }
        return null;
    }

    public static String get(String key) {
        return Database.execute(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT setting_value FROM settings WHERE setting_key = ?")) {
                ps.setString(1, key);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getString(1) : null;
                }
            }
        }, null);
    }

    public static boolean getBoolean(String key, boolean fallback) {
        String value = get(key);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }

    public static int getInt(String key, int fallback) {
        String value = get(key);
        return value != null && isInt(value) ? Integer.parseInt(value) : fallback;
    }

    public static void set(String key, String value) {
        Database.transaction(c -> {
            int updated;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE settings SET setting_value = ? WHERE setting_key = ?")) {
                ps.setString(1, value);
                ps.setString(2, key);
                updated = ps.executeUpdate();
            }
            if (updated == 0) {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO settings (setting_key, setting_value) VALUES (?, ?)")) {
                    ps.setString(1, key);
                    ps.setString(2, value);
                    ps.executeUpdate();
                }
            }
            return null;
        }, null);
    }

    public static void set(String key, int value) {
        set(key, Integer.toString(value));
    }

    public static void set(String key, boolean value) {
        set(key, Boolean.toString(value));
    }

    public static Map<String, String> all() {
        return Database.execute(c -> {
            Map<String, String> result = new TreeMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT setting_key, setting_value FROM settings");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString(1), rs.getString(2));
                }
            }
            return result;
        }, new TreeMap<>());
    }

    private static boolean isInt(String value) {
        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
