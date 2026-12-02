package com.filesystem.db;

import com.filesystem.core.FSNodeInfo;
import com.filesystem.core.FileSystem;
import com.filesystem.core.FileSystemException;
import com.filesystem.vfs.VirtualFileSystem;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Wraps a real {@link FileSystem} (virtual or local) and adds the database features to it:
 * <ul>
 *   <li>file versions - the old content is saved before a file is overwritten</li>
 *   <li>recycle bin   - a deleted file or folder is copied into the trash table first</li>
 *   <li>activity log  - changes are logged (the shell logs its own commands)</li>
 * </ul>
 * Because the shell talks to the {@code FileSystem} interface, it gets all of this
 * without any change to {@code VirtualFileSystem} or {@code LocalFileSystem}. The virtual file
 * system itself is still in memory only.
 *
 * If the database is unavailable every method simply passes through to the wrapped file system.
 */
public final class TrackedFileSystem implements FileSystem {
    public static final long MAX_VERSION_BYTES = 10L * 1024 * 1024;
    public static final long MAX_TRASH_BYTES = 50L * 1024 * 1024;
    public static final int MAX_TRASH_ITEMS = 5000;
    private static final int MAX_TRASH_DEPTH = 64;

    private final FileSystem delegate;
    private final String mode;

    private TrackedFileSystem(FileSystem delegate) {
        this.delegate = delegate;
        this.mode = delegate instanceof VirtualFileSystem ? "vfs" : "local";
    }

    public static TrackedFileSystem wrap(FileSystem fs) {
        return fs instanceof TrackedFileSystem tracked ? tracked : new TrackedFileSystem(fs);
    }

    public static FileSystem unwrap(FileSystem fs) {
        return fs instanceof TrackedFileSystem tracked ? tracked.delegate : fs;
    }

    /** "vfs" or "local". */
    public static String modeOf(FileSystem fs) {
        return wrap(fs).mode;
    }

    public String getMode() {
        return mode;
    }

    // ------------------------------------------------------------------ read-only calls (pass through)

    @Override
    public String getFileSystemType() {
        return delegate.getFileSystemType();
    }

    @Override
    public String getCurrentDirectory() {
        return delegate.getCurrentDirectory();
    }

    @Override
    public void changeDirectory(String path) throws FileSystemException {
        delegate.changeDirectory(path);
    }

    @Override
    public List<FSNodeInfo> listDirectory(String path, boolean showHidden) throws FileSystemException {
        return delegate.listDirectory(path, showHidden);
    }

    @Override
    public String readFile(String path) throws FileSystemException {
        return delegate.readFile(path);
    }

    @Override
    public byte[] readBytes(String path) throws FileSystemException {
        return delegate.readBytes(path);
    }

    @Override
    public List<FSNodeInfo> search(String query, String startPath) throws FileSystemException {
        return delegate.search(query, startPath);
    }

    @Override
    public FSNodeInfo getInfo(String path) throws FileSystemException {
        return delegate.getInfo(path);
    }

    @Override
    public String getTree(String path, int maxDepth) throws FileSystemException {
        return delegate.getTree(path, maxDepth);
    }

    @Override
    public long getDiskUsage(String path) throws FileSystemException {
        return delegate.getDiskUsage(path);
    }

    @Override
    public boolean exists(String path) {
        return delegate.exists(path);
    }

    @Override
    public boolean isDirectory(String path) {
        return delegate.isDirectory(path);
    }

    @Override
    public String resolvePath(String path) {
        return delegate.resolvePath(path);
    }

    // ------------------------------------------------------------------ changing calls

    @Override
    public void makeDirectory(String path, boolean createParents) throws FileSystemException {
        tracked("MKDIR", abs(path), null, () -> delegate.makeDirectory(path, createParents));
    }

    @Override
    public void createFile(String path) throws FileSystemException {
        snapshot(path); // some backends truncate an existing file here
        tracked("CREATE", abs(path), null, () -> delegate.createFile(path));
    }

    @Override
    public void writeFile(String path, String content, boolean append) throws FileSystemException {
        snapshot(path);
        tracked(append ? "APPEND" : "WRITE", abs(path), null, () -> delegate.writeFile(path, content, append));
    }

    @Override
    public void writeBytes(String path, byte[] data) throws FileSystemException {
        snapshot(path);
        tracked("WRITE", abs(path), null, () -> delegate.writeBytes(path, data));
    }

    @Override
    public void copy(String sourcePath, String destPath, boolean recursive) throws FileSystemException {
        String target = effectiveDestination(sourcePath, destPath);
        if (!delegate.isDirectory(sourcePath)) {
            snapshot(target); // the copy overwrites an existing destination file
        }
        tracked("COPY", abs(sourcePath), "-> " + abs(target),
                () -> delegate.copy(sourcePath, destPath, recursive));
    }

    @Override
    public void move(String sourcePath, String destPath) throws FileSystemException {
        String source = abs(sourcePath);
        String target = effectiveDestination(sourcePath, destPath);
        if (!delegate.isDirectory(sourcePath)) {
            snapshot(target); // the move overwrites an existing destination file
        }
        tracked("MOVE", source, "-> " + abs(target), () -> delegate.move(sourcePath, destPath));
        if (Database.isAvailable() && !source.equals(abs(target))) {
            VersionDao.rename(mode, source, abs(target)); // saved versions follow the file
        }
    }

    @Override
    public void delete(String path, boolean recursive) throws FileSystemException {
        String batch = Database.isAvailable() && delegate.exists(path) ? moveToTrash(path, recursive) : null;
        try {
            tracked("DELETE", abs(path), batch != null ? "kept in trash" : null,
                    () -> delegate.delete(path, recursive));
        } catch (FileSystemException | RuntimeException e) {
            if (batch != null) {
                TrashDao.deleteBatch(batch); // the delete failed, so nothing belongs in the bin
            }
            throw e;
        }
    }

    // ------------------------------------------------------------------ operations used by the commands

    /**
     * Brings back a saved version of a file. The current content is saved as a new version first,
     * so a restore can itself be undone. Returns the version number that was restored.
     */
    public int restoreVersion(String path, Integer versionNo) throws FileSystemException {
        String abs = abs(path);
        List<VersionInfo> versions = VersionDao.list(mode, abs);
        if (versions.isEmpty()) {
            throw new FileSystemException("No saved versions for: " + abs);
        }
        int number = versionNo != null ? versionNo : versions.get(0).versionNo();
        byte[] data = VersionDao.content(mode, abs, number);
        if (data == null) {
            throw new FileSystemException("Version " + number + " does not exist for: " + abs);
        }
        snapshot(path);
        delegate.writeBytes(path, data);
        return number;
    }

    public List<VersionInfo> listVersions(String path) {
        return VersionDao.list(mode, abs(path));
    }

    public List<TrashDao.Item> listTrash() {
        return TrashDao.listRoots(mode);
    }

    /**
     * Puts a deleted item back. {@code destination} may be null (original place), a new path,
     * or an existing folder (the item is restored inside it). Returns the path it was restored to.
     */
    public String restoreFromTrash(long id, String destination) throws FileSystemException {
        TrashDao.Item item = TrashDao.findRoot(mode, id);
        if (item == null) {
            throw new FileSystemException("No item with id " + id + " in the trash.");
        }
        List<TrashDao.Row> rows = TrashDao.rows(item.batchId());
        if (rows.isEmpty()) {
            throw new FileSystemException("Trash item " + id + " has no stored data.");
        }

        String originalRoot = item.path();
        String target = originalRoot;
        if (destination != null && !destination.isBlank()) {
            target = delegate.resolvePath(destination);
            if (delegate.isDirectory(target)) {
                target = join(target, nameOf(originalRoot));
            }
        }
        if (delegate.exists(target)) {
            throw new FileSystemException("Cannot restore, already exists: " + target
                    + " (give another place: trash restore " + id + " <new_path>)");
        }

        String parent = parentOf(target);
        if (!parent.isEmpty() && !delegate.isDirectory(parent)) {
            delegate.makeDirectory(parent, true);
        }

        for (TrashDao.Row row : rows) {
            String restored = target + row.path().substring(originalRoot.length());
            if (row.dir()) {
                delegate.makeDirectory(restored, false);
            } else {
                delegate.writeBytes(restored, row.content() == null ? new byte[0] : row.content());
            }
        }
        TrashDao.deleteBatch(item.batchId());
        return target;
    }

    public int emptyTrash() {
        return TrashDao.empty(mode);
    }

    public void purgeTrashItem(long id) throws FileSystemException {
        TrashDao.Item item = TrashDao.findRoot(mode, id);
        if (item == null) {
            throw new FileSystemException("No item with id " + id + " in the trash.");
        }
        TrashDao.deleteBatch(item.batchId());
    }

    /** Writes one row to the log on behalf of the caller (used for imports and exports). */
    public void logAction(String action, String path, boolean ok, String message) {
        LogDao.add(mode, AuditContext.source(), action, path, ok, message);
    }

    // ------------------------------------------------------------------ internals

    @FunctionalInterface
    private interface FsAction {
        void run() throws FileSystemException;
    }

    private void tracked(String action, String absPath, String message, FsAction work) throws FileSystemException {
        try {
            work.run();
        } catch (FileSystemException | RuntimeException e) {
            logChange(action, absPath, false, e.getMessage());
            throw e;
        }
        logChange(action, absPath, true, message);
    }

    private void logChange(String action, String absPath, boolean ok, String message) {
        if (!AuditContext.isQuiet() && Database.isAvailable()) {
            LogDao.add(mode, AuditContext.source(), action, absPath, ok, message);
        }
    }

    /** Saves the file's current content as a version, before something overwrites it. */
    private void snapshot(String path) {
        if (!Database.isAvailable()) {
            return;
        }
        try {
            if (!delegate.exists(path) || delegate.isDirectory(path)) {
                return;
            }
            FSNodeInfo info = delegate.getInfo(path);
            if (info.getSize() > MAX_VERSION_BYTES) {
                System.err.println("[AFPFS-DB] '" + info.getName() + "' is larger than "
                        + Format.size(MAX_VERSION_BYTES) + ", so no version was saved.");
                return;
            }
            VersionDao.save(mode, delegate.resolvePath(path), delegate.readBytes(path));
        } catch (FileSystemException | RuntimeException e) {
            Database.warn("Could not save a version of '" + path + "': " + e.getMessage());
        }
    }

    /** Copies the item into the trash table. Returns the batch id, or null if it could not or should not be kept. */
    private String moveToTrash(String path, boolean recursive) {
        try {
            if (delegate.isDirectory(path) && !recursive && !delegate.listDirectory(path, true).isEmpty()) {
                return null; // the real delete will refuse with its usual "not empty" message
            }
            long total = delegate.getDiskUsage(path);
            if (total > MAX_TRASH_BYTES) {
                System.err.println("[AFPFS-DB] '" + nameOf(abs(path)) + "' is larger than "
                        + Format.size(MAX_TRASH_BYTES) + "; it will be deleted permanently (not kept in trash).");
                return null;
            }
            List<TrashDao.Row> rows = new ArrayList<>();
            collect(path, true, total, rows, 0);
            String batch = TrashDao.insertBatch(mode, rows);
            if (batch == null) {
                System.err.println("[AFPFS-DB] Could not save '" + nameOf(abs(path))
                        + "' to the trash; it will be deleted permanently.");
            }
            return batch;
        } catch (FileSystemException | RuntimeException e) {
            System.err.println("[AFPFS-DB] '" + nameOf(abs(path)) + "' cannot be kept in trash ("
                    + e.getMessage() + "); it will be deleted permanently.");
            return null;
        }
    }

    private void collect(String path, boolean root, long rootSize, List<TrashDao.Row> rows, int depth)
            throws FileSystemException {
        if (rows.size() >= MAX_TRASH_ITEMS || depth > MAX_TRASH_DEPTH) {
            throw new FileSystemException("too many items (limit " + MAX_TRASH_ITEMS + ")");
        }
        FSNodeInfo info = delegate.getInfo(path);
        String abs = delegate.resolvePath(path);
        if (info.isDirectory()) {
            rows.add(new TrashDao.Row(abs, info.getName(), true, root, null, root ? rootSize : 0));
            for (FSNodeInfo child : delegate.listDirectory(path, true)) {
                collect(child.getPath(), false, 0, rows, depth + 1);
            }
        } else {
            byte[] data = delegate.readBytes(path);
            rows.add(new TrashDao.Row(abs, info.getName(), false, root, data, data.length));
        }
    }

    private String effectiveDestination(String source, String dest) {
        try {
            if (delegate.isDirectory(dest)) {
                return join(delegate.resolvePath(dest), nameOf(delegate.resolvePath(source)));
            }
        } catch (RuntimeException ignored) {
            // fall through to the plain destination
        }
        return dest;
    }

    private String join(String dir, String name) {
        if (mode.equals("local")) {
            return Paths.get(dir, name).toString();
        }
        return dir.endsWith("/") ? dir + name : dir + "/" + name;
    }

    private String abs(String path) {
        try {
            return delegate.resolvePath(path);
        } catch (RuntimeException e) {
            return path;
        }
    }

    private static String nameOf(String abs) {
        int i = Math.max(abs.lastIndexOf('/'), abs.lastIndexOf('\\'));
        return i >= 0 ? abs.substring(i + 1) : abs;
    }

    private static String parentOf(String abs) {
        int i = Math.max(abs.lastIndexOf('/'), abs.lastIndexOf('\\'));
        if (i < 0) {
            return "";
        }
        if (i == 0) {
            return abs.substring(0, 1);
        }
        if (abs.charAt(i - 1) == ':') {
            return abs.substring(0, i + 1);
        }
        return abs.substring(0, i);
    }
}
