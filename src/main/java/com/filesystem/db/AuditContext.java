package com.filesystem.db;

/**
 * Tells {@link TrackedFileSystem} who is acting, so every action is logged exactly once.
 *
 * The shell logs each command itself, so while a command runs the file system stays quiet.
 * Outside a command the file system logs each change itself.
 */
public final class AuditContext {
    private static final ThreadLocal<String> SOURCE = ThreadLocal.withInitial(() -> "CLI");
    private static final ThreadLocal<Integer> QUIET = ThreadLocal.withInitial(() -> 0);

    private AuditContext() {
    }

    /** Use in try-with-resources: {@code try (var s = AuditContext.cli()) { ... }} */
    public static Scope cli() {
        return new Scope("CLI");
    }

    /** Suppresses the file system's own logging, e.g. because the caller writes a more specific row. */
    public static Scope quiet() {
        return new Scope(null);
    }

    public static String source() {
        return SOURCE.get();
    }

    public static boolean isQuiet() {
        return QUIET.get() > 0;
    }

    public static final class Scope implements AutoCloseable {
        private final String previousSource;

        private Scope(String newSource) {
            this.previousSource = SOURCE.get();
            if (newSource != null) {
                SOURCE.set(newSource);
            }
            QUIET.set(QUIET.get() + 1);
        }

        @Override
        public void close() {
            SOURCE.set(previousSource);
            QUIET.set(Math.max(0, QUIET.get() - 1));
        }
    }
}
