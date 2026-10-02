package com.filesystem.core;

import java.util.List;

/**
 * Implemented by storage backends that support a recoverable trash instead of
 * permanent deletion.
 *
 * Kept separate from {@link FileSystem} so a backend that cannot offer recovery
 * (a read-only mount, for example) simply does not implement it, and callers ask
 * with {@code instanceof} rather than guessing from an exception message.
 */
public interface TrashAware {

    /** The backend half of a trash id, i.e. {@link TrashBin#VFS_BACKEND}. */
    String getTrashBackendId();

    /** The ledger shared by every backend instance in the current shell session. */
    TrashBin getTrashBin();

    /**
     * Move an item into the trash. The payload stays intact and is later recoverable
     * with {@link #restore(String, String)}.
     *
     * @return the ledger entry describing what was moved
     */
    TrashEntry moveToTrash(String path) throws FileSystemException;

    /**
     * Put a trashed item back.
     *
     * @param trashId    id from {@link TrashBin#list()}
     * @param targetPath {@code null} to restore into the original directory under the
     *                   original name; otherwise either a directory to restore into or a
     *                   full destination path that also renames the item
     * @return the full path the item now lives at
     */
    String restore(String trashId, String targetPath) throws FileSystemException;

    /** Permanently delete one trashed item's payload. */
    void purgeEntry(String trashId) throws FileSystemException;

    /** Permanently delete every trashed payload belonging to this backend. */
    int purgeAll() throws FileSystemException;

    /** Convenience view of this backend's entries, newest first. */
    default List<TrashEntry> listTrash() {
        return getTrashBin().listForBackend(getTrashBackendId());
    }
}
