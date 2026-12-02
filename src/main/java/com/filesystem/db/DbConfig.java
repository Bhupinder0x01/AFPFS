package com.filesystem.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * The one place that decides which MySQL database AFPFS talks to.
 *
 * Order of precedence for each value:
 *   1. a JVM system property   (-Dafpfs.db.url=..., -Dafpfs.db.user=..., -Dafpfs.db.password=...)
 *   2. the file afpfs-db.properties in the working directory (keys db.url, db.user, db.password)
 *   3. the built-in default: MySQL on localhost:3306, database "afpfs", user "root", empty password
 */
public final class DbConfig {
    /** createDatabaseIfNotExist lets AFPFS create the "afpfs" schema itself the first time it connects. */
    public static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/afpfs"
                    + "?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    public static final String DEFAULT_USER = "root";
    public static final String CONFIG_FILE = "afpfs-db.properties";

    private final String url;
    private final String user;
    private final String password;

    private DbConfig(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static DbConfig load() {
        Properties props = new Properties();
        Path file = Paths.get(System.getProperty("afpfs.db.config", CONFIG_FILE));
        if (Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                props.load(in);
            } catch (IOException ignored) {
                // fall back to defaults
            }
        }
        return new DbConfig(
                pick("afpfs.db.url", props.getProperty("db.url"), DEFAULT_URL),
                pick("afpfs.db.user", props.getProperty("db.user"), DEFAULT_USER),
                pick("afpfs.db.password", props.getProperty("db.password"), ""));
    }

    private static String pick(String systemProperty, String fromFile, String fallback) {
        String value = System.getProperty(systemProperty);
        if (value == null || value.isBlank()) {
            value = fromFile;
        }
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }

    public String url() {
        return url;
    }

    public String user() {
        return user;
    }

    public String password() {
        return password;
    }
}
