package com.filesystem.cli;

import com.filesystem.core.FSNodeInfo;
import com.filesystem.core.FileSystem;
import com.filesystem.core.FileSystemException;
import com.filesystem.local.LocalFileSystem;
import com.filesystem.vfs.VirtualFileSystem;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * zip / unzip support built on {@code java.util.zip} and the {@link FileSystem}
 * interface, so archives work identically in virtual and local storage.
 *
 * Archives are assembled in memory and capped: this project has no streaming storage
 * layer, and an unbounded in-memory archive is an out-of-memory crash waiting to happen.
 */
public final class ZipArchive {

    /** An archive larger than this is refused instead of risking an OOM. */
    public static final long MAX_ARCHIVE_SIZE = 64L * 1024 * 1024;

    /** A single member larger than this is skipped. */
    public static final long MAX_ENTRY_SIZE = 32L * 1024 * 1024;

    private static final int MAX_WALK_DEPTH = 64;

    /** Directory names never swept into an archive. */
    private static final Set<String> EXCLUDED_DIRECTORIES = Set.of(
            VirtualFileSystem.TRASH_DIRECTORY,
            LocalFileSystem.TRASH_DIRECTORY_NAME);

    /** What {@link #create} did, so the command can report honestly. */
    public record CreateReport(int entries, long compressedBytes, List<String> skipped) {
    }

    /** One member of an archive, as reported by {@code unzip -l}. */
    public record EntryInfo(String name, boolean directory, long compressedSize, long size) {
    }

    private ZipArchive() {
    }

    /**
     * Build an archive holding {@code sourcePath} (a file, or a whole directory tree).
     *
     * @param recursive required for directories, matching {@code cp}
     */
    public static CreateReport create(FileSystem fs, String sourcePath, String archivePath,
                                      boolean recursive) throws FileSystemException {
        String absoluteSource = fs.resolvePath(sourcePath);
        String absoluteArchive = fs.resolvePath(archivePath);

        if (!fs.exists(absoluteSource)) {
            throw new FileSystemException("Source not found: " + sourcePath);
        }
        if (absoluteSource.equals(absoluteArchive)) {
            throw new FileSystemException("Cannot zip a file into itself: " + sourcePath);
        }

        List<FileToArchive> toArchive = new ArrayList<>();

        if (fs.isDirectory(absoluteSource)) {
            if (!recursive) {
                throw new FileSystemException("Cannot zip a directory without recursive flag (-r): " + sourcePath);
            }
            // Entry names are rooted at the source directory's own name, matching
            // `zip -r backup.zip docs` -> docs/notes.txt, so extraction can rebuild
            // the tree instead of dumping every file into the destination.
            String root = leafName(absoluteSource) + "/";
            toArchive.add(new FileToArchive(absoluteSource, root));
            collectTree(fs, absoluteSource, root, toArchive, 0);
        } else {
            String name = leafName(absoluteSource);
            toArchive.add(new FileToArchive(absoluteSource, name));
        }

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        List<String> skipped = new ArrayList<>();
        int written = 0;

        try (ZipOutputStream zip = new ZipOutputStream(buffer)) {
            for (FileToArchive item : toArchive) {
                if (item.path.equals(absoluteArchive)) {
                    continue; // never archive the archive we are writing
                }

                if (item.isDirectory()) {
                    zip.putNextEntry(new ZipEntry(item.entryName));
                    zip.closeEntry();
                    written++;
                    continue;
                }

                FSNodeInfo info = fs.getInfo(item.path);
                if (info.getSize() > MAX_ENTRY_SIZE) {
                    skipped.add(item.entryName + " (larger than " + (MAX_ENTRY_SIZE / 1024 / 1024) + " MB)");
                    continue;
                }
                byte[] data = fs.readBytes(item.path);
                zip.putNextEntry(new ZipEntry(item.entryName));
                zip.write(data);
                zip.closeEntry();
                written++;

                if (buffer.size() > MAX_ARCHIVE_SIZE) {
                    throw new FileSystemException("Archive exceeds the " + (MAX_ARCHIVE_SIZE / 1024 / 1024)
                            + " MB limit after " + written + " entries.");
                }
            }
        } catch (IOException e) {
            throw new FileSystemException("Failed to create archive: " + e.getMessage(), e);
        }

        byte[] archive = buffer.toByteArray();
        fs.writeBytes(absoluteArchive, archive);
        return new CreateReport(written, archive.length, skipped);
    }

    /** Read an archive's table of contents without extracting anything. */
    public static List<EntryInfo> list(FileSystem fs, String archivePath) throws FileSystemException {
        byte[] data = readArchiveBytes(fs, archivePath);
        List<EntryInfo> entries = new ArrayList<>();

        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                // ZipInputStream does not know an entry's uncompressed size until it has
                // been read, so measure it instead of trusting getSize(), which reports -1.
                long size = entry.isDirectory() ? 0 : countEntryBytes(zip);
                entries.add(new EntryInfo(entry.getName(), entry.isDirectory(), size, size));
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new FileSystemException("Failed to read archive: " + e.getMessage(), e);
        }

        if (entries.isEmpty()) {
            throw new FileSystemException("Archive contains no entries: " + archivePath);
        }
        return entries;
    }

    private static long countEntryBytes(ZipInputStream zip) throws IOException {
        byte[] chunk = new byte[8192];
        long total = 0;
        int read;
        while ((read = zip.read(chunk)) != -1) {
            total += read;
        }
        return total;
    }

    /**
     * Extract an archive.
     *
     * @param destDir directory to extract into, created if missing
     * @param force   when false, extraction aborts if a member already exists
     * @return number of members written
     */
    public static int extract(FileSystem fs, String archivePath, String destDir, boolean force)
            throws FileSystemException {
        byte[] data = readArchiveBytes(fs, archivePath);
        String absoluteDest = fs.resolvePath(destDir);

        if (!fs.exists(absoluteDest)) {
            fs.makeDirectory(absoluteDest, true);
        }
        if (!fs.isDirectory(absoluteDest)) {
            throw new FileSystemException("Destination is not a directory: " + destDir);
        }

        int extracted = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String safeName = sanitizeEntryName(entry.getName());
                if (safeName == null) {
                    throw new FileSystemException("Archive contains an unsafe entry name: "
                            + entry.getName());
                }

                String targetPath = absoluteDest + "/" + safeName;

                if (entry.isDirectory()) {
                    // Extraction is idempotent for directories: re-extracting an archive
                    // that already landed must not fail on the directories it recreates.
                    if (!fs.exists(targetPath)) {
                        fs.makeDirectory(targetPath, true);
                    } else if (!fs.isDirectory(targetPath)) {
                        throw new FileSystemException("Archive entry collides with a file: " + targetPath);
                    }
                } else {
                    String parent = targetPath.substring(0, targetPath.lastIndexOf('/'));
                    if (!parent.isEmpty() && !fs.exists(parent)) {
                        fs.makeDirectory(parent, true);
                    }
                    if (!force && fs.exists(targetPath)) {
                        throw new FileSystemException("Refusing to overwrite " + targetPath
                                + ". Re-run with -f to overwrite.");
                    }
                    byte[] payload = readEntry(zip);
                    fs.writeBytes(targetPath, payload);
                }
                extracted++;
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new FileSystemException("Failed to extract archive: " + e.getMessage(), e);
        }

        return extracted;
    }

    private static byte[] readArchiveBytes(FileSystem fs, String archivePath) throws FileSystemException {
        String absolute = fs.resolvePath(archivePath);
        if (!fs.exists(absolute)) {
            throw new FileSystemException("Archive not found: " + archivePath);
        }
        if (fs.isDirectory(absolute)) {
            throw new FileSystemException("Expected an archive file but found a directory: " + archivePath);
        }

        byte[] data = fs.readBytes(absolute);
        if (data.length < 4 || data[0] != 'P' || data[1] != 'K') {
            throw new FileSystemException("Not a zip archive (missing PK header): " + archivePath);
        }
        if (data.length > MAX_ARCHIVE_SIZE) {
            throw new FileSystemException("Archive is larger than the "
                    + (MAX_ARCHIVE_SIZE / 1024 / 1024) + " MB limit: " + archivePath);
        }
        return data;
    }

    private static void collectTree(FileSystem fs, String directory, String prefix,
                                    List<FileToArchive> out, int depth) throws FileSystemException {
        if (depth > MAX_WALK_DEPTH) {
            return;
        }
        for (FSNodeInfo entry : fs.listDirectory(directory, false)) {
            if (entry.isDirectory()) {
                if (EXCLUDED_DIRECTORIES.contains(entry.getName())) {
                    continue;
                }
                String childPrefix = prefix + entry.getName() + "/";
                // Record the directory itself so empty directories survive the round trip.
                out.add(new FileToArchive(entry.getPath(), childPrefix));
                collectTree(fs, entry.getPath(), childPrefix, out, depth + 1);
            } else {
                out.add(new FileToArchive(entry.getPath(), prefix + entry.getName()));
            }
        }
    }

    /**
     * A directory member is recorded as a trailing-slash entry name with no source path,
     * so empty directories survive a zip/unzip round trip.
     */
    private record FileToArchive(String path, String entryName) {
        boolean isDirectory() {
            return entryName.endsWith("/");
        }
    }

    /**
     * Reject absolute paths and any entry that would climb out of the extraction
     * directory. Without this, a crafted archive can write anywhere the process can.
     *
     * @return the safe relative path, or null when the entry must be refused
     */
    private static String sanitizeEntryName(String rawName) {
        if (rawName == null || rawName.isEmpty()) {
            return null;
        }
        String name = rawName.replace('\\', '/');
        if (name.startsWith("/") || name.contains(":")) {
            return null;
        }

        Deque<String> stack = new ArrayDeque<>();
        for (String part : name.split("/")) {
            if (part.isEmpty() || part.equals(".")) {
                continue;
            }
            if (part.equals("..")) {
                if (stack.isEmpty()) {
                    return null; // climbing above the extraction directory
                }
                stack.removeLast();
                continue;
            }
            if (part.indexOf('\0') >= 0) {
                return null;
            }
            stack.addLast(part);
        }
        if (stack.isEmpty()) {
            return null;
        }
        return String.join("/", stack);
    }

    private static byte[] readEntry(ZipInputStream zip) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        while ((read = zip.read(chunk)) != -1) {
            out.write(chunk, 0, read);
            if (out.size() > MAX_ENTRY_SIZE) {
                throw new IOException("Archive entry expands beyond the "
                        + (MAX_ENTRY_SIZE / 1024 / 1024) + " MB limit");
            }
        }
        return out.toByteArray();
    }

    private static String leafName(String path) throws FileSystemException {
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0 || lastSlash == path.length() - 1) {
            throw new FileSystemException("Cannot determine file name for: " + path);
        }
        return path.substring(lastSlash + 1);
    }
}
