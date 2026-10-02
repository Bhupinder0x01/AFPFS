package com.filesystem.core;

/**
 * A snapshot of an item that was moved into the trash instead of being deleted.
 * The name fields are simple names (not full paths) so an entry can be restored
 * back into whichever directory it originally lived in.
 */
public class TrashEntry {
    private final String id;
    private final String originalName;
    private final String originalPath;
    private final String trashName;
    private final boolean directory;
    private final long size;
    private final long deletedAt;

    public TrashEntry(String id, String originalName, String originalPath, String trashName,
                      boolean directory, long size, long deletedAt) {
        this.id = id;
        this.originalName = originalName;
        this.originalPath = originalPath;
        this.trashName = trashName;
        this.directory = directory;
        this.size = size;
        this.deletedAt = deletedAt;
    }

    public String getId() {
        return id;
    }

    /** Name the item had before it was trashed. */
    public String getOriginalName() {
        return originalName;
    }

    /** Full path the item had before it was trashed. */
    public String getOriginalPath() {
        return originalPath;
    }

    /** Name the item carries inside the trash. */
    public String getTrashName() {
        return trashName;
    }

    public boolean isDirectory() {
        return directory;
    }

    public long getSize() {
        return size;
    }

    public long getDeletedAt() {
        return deletedAt;
    }

    public String getFormattedDeletedAt() {
        if (deletedAt <= 0) {
            return "-";
        }
        return java.time.LocalDateTime
                .ofInstant(java.time.Instant.ofEpochMilli(deletedAt), java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}
