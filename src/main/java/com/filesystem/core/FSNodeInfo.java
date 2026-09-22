package com.filesystem.core;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class FSNodeInfo {
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String name;
    private final String path;
    private final boolean directory;
    private final long size;
    private final long modifiedTime;
    private final long createdTime;
    private final boolean readable;
    private final boolean writable;
    private final boolean executable;
    private final boolean hidden;

    public FSNodeInfo(String name, String path, boolean directory, long size,
                      long modifiedTime, long createdTime,
                      boolean readable, boolean writable, boolean executable, boolean hidden) {
        this.name = name;
        this.path = path;
        this.directory = directory;
        this.size = size;
        this.modifiedTime = modifiedTime;
        this.createdTime = createdTime;
        this.readable = readable;
        this.writable = writable;
        this.executable = executable;
        this.hidden = hidden;
    }

    public String getName() {
        return name;
    }

    public String getPath() {
        return path;
    }

    public boolean isDirectory() {
        return directory;
    }

    public long getSize() {
        return size;
    }

    public long getModifiedTime() {
        return modifiedTime;
    }

    public long getCreatedTime() {
        return createdTime;
    }

    public boolean isReadable() {
        return readable;
    }

    public boolean isWritable() {
        return writable;
    }

    public boolean isExecutable() {
        return executable;
    }

    public boolean isHidden() {
        return hidden;
    }

    public String getFormattedSize() {
        if (directory) {
            return "<DIR>";
        }
        if (size < 1024) {
            return size + " B";
        }
        int exp = (int) (Math.log(size) / Math.log(1024));
        char unit = "KMGTPE".charAt(exp - 1);
        return String.format("%.1f %sB", size / Math.pow(1024, exp), unit);
    }

    public String getFormattedModifiedTime() {
        if (modifiedTime <= 0) {
            return "-";
        }
        LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(modifiedTime), ZoneId.systemDefault());
        return dt.format(DATE_FORMATTER);
    }

    public String getPermissionsString() {
        StringBuilder sb = new StringBuilder();
        sb.append(directory ? 'd' : '-');
        sb.append(readable ? 'r' : '-');
        sb.append(writable ? 'w' : '-');
        sb.append(executable ? 'x' : '-');
        return sb.toString();
    }

    @Override
    public String toString() {
        return String.format("%s %8s %s %s",
                getPermissionsString(),
                getFormattedSize(),
                getFormattedModifiedTime(),
                name + (directory ? "/" : ""));
    }
}
