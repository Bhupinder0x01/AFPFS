package com.filesystem.db;

public record LogEntry(long id, long timestamp, String mode, String source,
                       String action, String path, String status, String message) {
    public boolean failed() {
        return "FAIL".equals(status);
    }
}
