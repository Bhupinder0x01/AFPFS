package com.filesystem.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory ledger of everything moved into a file system's trash.
 *
 * The ledger is intentionally shared between {@code VirtualFileSystem} and
 * {@code LocalFileSystem} so {@code mode local} -> {@code mode vfs} can never
 * orphan a trashed item: trash ids are namespaced as {@code VFS#1} / {@code LOCAL#1}
 * so restoring an entry always targets the backend it came from.
 */
public final class TrashBin {
    public static final String VFS_BACKEND = "VFS";
    public static final String LOCAL_BACKEND = "LOCAL";

    /** Entries older than this are removed when the trash reaches its size limit. */
    public static final int MAX_ENTRIES = 200;

    /** Names a restored item collides with, listed for the caller to resolve. */
    public static class CollisionException extends FileSystemException {
        private static final long serialVersionUID = 1L;

        private final String suggestedName;

        public CollisionException(String message, String suggestedName) {
            super(message);
            this.suggestedName = suggestedName;
        }

        /** A free name in the original directory, or null if none could be derived. */
        public String getSuggestedName() {
            return suggestedName;
        }
    }

    private final Map<String, TrashEntry> entries = new LinkedHashMap<>();
    private int sequence;

    /**
     * Reserve the next trash id for a backend, e.g. {@code VFS#4}.
     * The backend owns the actual payload under its trash directory using the same suffix.
     */
    public synchronized String nextId(String backend) {
        return backend + "#" + (++sequence);
    }

    public synchronized void add(TrashEntry entry) {
        entries.put(entry.getId(), entry);
        evictOldest();
    }

    public synchronized TrashEntry get(String id) {
        return id == null ? null : entries.get(id);
    }

    public synchronized boolean contains(String id) {
        return id != null && entries.containsKey(id);
    }

    /** Newest first, which is what {@code trashlist} and age-based eviction both want. */
    public synchronized List<TrashEntry> list() {
        List<TrashEntry> result = new ArrayList<>(entries.values());
        result.sort(Comparator.comparingLong(TrashEntry::getDeletedAt).reversed());
        return result;
    }

    public synchronized List<TrashEntry> listForBackend(String backend) {
        List<TrashEntry> result = new ArrayList<>();
        for (TrashEntry entry : entries.values()) {
            if (entry.getId().startsWith(backend + "#")) {
                result.add(entry);
            }
        }
        result.sort(Comparator.comparingLong(TrashEntry::getDeletedAt).reversed());
        return result;
    }

    public synchronized TrashEntry remove(String id) {
        return entries.remove(id);
    }

    /** Remove every entry belonging to a backend, newest first. Returns how many were dropped. */
    public synchronized int removeBackend(String backend) {
        int removed = 0;
        for (String id : new ArrayList<>(entries.keySet())) {
            if (id.startsWith(backend + "#")) {
                entries.remove(id);
                removed++;
            }
        }
        return removed;
    }

    public synchronized void removeWhere(Collection<String> ids) {
        for (String id : ids) {
            entries.remove(id);
        }
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized long totalSize() {
        long total = 0;
        for (TrashEntry entry : entries.values()) {
            total += entry.getSize();
        }
        return total;
    }

    public synchronized void clear() {
        entries.clear();
    }

    private void evictOldest() {
        if (entries.size() <= MAX_ENTRIES) {
            return;
        }
        List<TrashEntry> oldestFirst = new ArrayList<>(entries.values());
        oldestFirst.sort(Comparator.comparingLong(TrashEntry::getDeletedAt));
        int toDrop = entries.size() - MAX_ENTRIES;
        for (int i = 0; i < toDrop && i < oldestFirst.size(); i++) {
            entries.remove(oldestFirst.get(i).getId());
        }
    }
}
