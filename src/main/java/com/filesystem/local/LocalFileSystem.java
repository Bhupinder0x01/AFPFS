package com.filesystem.local;

import com.filesystem.core.FSNodeInfo;
import com.filesystem.core.FileSystem;
import com.filesystem.core.FileSystemException;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class LocalFileSystem implements FileSystem {
    private Path currentDirectory;

    public LocalFileSystem() {
        this(Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize());
    }

    public LocalFileSystem(Path initialDirectory) {
        this.currentDirectory = initialDirectory.toAbsolutePath().normalize();
    }

    @Override
    public String getFileSystemType() {
        return "AFPFS Local Storage (Host OS)";
    }

    @Override
    public synchronized String getCurrentDirectory() {
        return currentDirectory.toString();
    }

    @Override
    public synchronized void changeDirectory(String path) throws FileSystemException {
        if (path == null || path.trim().isEmpty() || path.equals("~")) {
            currentDirectory = Paths.get(System.getProperty("user.home")).toAbsolutePath().normalize();
            return;
        }

        Path target = toAbsolutePath(path);
        if (!Files.exists(target)) {
            throw new FileSystemException("Directory not found: " + path);
        }
        if (!Files.isDirectory(target)) {
            throw new FileSystemException("Not a directory: " + path);
        }
        currentDirectory = target;
    }

    @Override
    public synchronized List<FSNodeInfo> listDirectory(String path, boolean showHidden) throws FileSystemException {
        Path targetDir = (path == null || path.trim().isEmpty()) ? currentDirectory : toAbsolutePath(path);
        if (!Files.exists(targetDir)) {
            throw new FileSystemException("Path not found: " + path);
        }
        if (!Files.isDirectory(targetDir)) {
            throw new FileSystemException("Not a directory: " + path);
        }

        List<FSNodeInfo> result = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(targetDir)) {
            for (Path entry : stream) {
                boolean isHidden = Files.isHidden(entry) || entry.getFileName().toString().startsWith(".");
                if (!showHidden && isHidden) {
                    continue;
                }
                result.add(createNodeInfo(entry));
            }
        } catch (IOException e) {
            throw new FileSystemException("Error listing directory: " + e.getMessage(), e);
        }

        result.sort((a, b) -> {
            if (a.isDirectory() != b.isDirectory()) {
                return a.isDirectory() ? -1 : 1;
            }
            return a.getName().compareToIgnoreCase(b.getName());
        });
        return result;
    }

    @Override
    public synchronized void makeDirectory(String path, boolean createParents) throws FileSystemException {
        Path target = toAbsolutePath(path);
        try {
            if (createParents) {
                Files.createDirectories(target);
            } else {
                Files.createDirectory(target);
            }
        } catch (FileAlreadyExistsException e) {
            throw new FileSystemException("Directory already exists: " + path, e);
        } catch (IOException e) {
            throw new FileSystemException("Failed to create directory: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void createFile(String path) throws FileSystemException {
        Path target = toAbsolutePath(path);
        try {
            if (Files.exists(target)) {
                throw new FileSystemException("File already exists: " + path);
            }
            if (target.getParent() != null && !Files.exists(target.getParent())) {
                Files.createDirectories(target.getParent());
            }
            Files.createFile(target);
        } catch (IOException e) {
            throw new FileSystemException("Failed to create file: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void writeFile(String path, String content, boolean append) throws FileSystemException {
        Path target = toAbsolutePath(path);
        try {
            if (target.getParent() != null && !Files.exists(target.getParent())) {
                Files.createDirectories(target.getParent());
            }
            OpenOption[] options;
            if (append) {
                options = new OpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND};
            } else {
                options = new OpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING};
            }
            Files.writeString(target, content != null ? content : "", options);
        } catch (IOException e) {
            throw new FileSystemException("Failed to write to file: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized String readFile(String path) throws FileSystemException {
        Path target = toAbsolutePath(path);
        if (!Files.exists(target)) {
            throw new FileSystemException("File not found: " + path);
        }
        if (Files.isDirectory(target)) {
            throw new FileSystemException("Cannot read directory as file: " + path);
        }
        try {
            return Files.readString(target);
        } catch (IOException e) {
            throw new FileSystemException("Failed to read file: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void writeBytes(String path, byte[] data) throws FileSystemException {
        Path target = toAbsolutePath(path);
        try {
            if (target.getParent() != null && !Files.exists(target.getParent())) {
                Files.createDirectories(target.getParent());
            }
            Files.write(target, data != null ? data : new byte[0],
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            throw new FileSystemException("Failed to write bytes to file: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized byte[] readBytes(String path) throws FileSystemException {
        Path target = toAbsolutePath(path);
        if (!Files.exists(target)) {
            throw new FileSystemException("File not found: " + path);
        }
        if (Files.isDirectory(target)) {
            throw new FileSystemException("Cannot read directory as file: " + path);
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new FileSystemException("Failed to read file bytes: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void delete(String path, boolean recursive) throws FileSystemException {
        Path target = toAbsolutePath(path);
        if (!Files.exists(target)) {
            throw new FileSystemException("Path not found: " + path);
        }

        if (Files.isDirectory(target)) {
            if (!recursive) {
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(target)) {
                    if (stream.iterator().hasNext()) {
                        throw new FileSystemException("Directory is not empty: " + path + ". Use -r for recursive delete.");
                    }
                } catch (IOException e) {
                    throw new FileSystemException("Error checking directory: " + e.getMessage(), e);
                }
            }
            deleteRecursive(target);
        } else {
            try {
                Files.delete(target);
            } catch (IOException e) {
                throw new FileSystemException("Failed to delete file: " + e.getMessage(), e);
            }
        }
    }

    private void deleteRecursive(Path path) throws FileSystemException {
        try {
            Files.walkFileTree(path, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    if (exc != null) {
                        throw exc;
                    }
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new FileSystemException("Error deleting recursively: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void copy(String sourcePath, String destPath, boolean recursive) throws FileSystemException {
        Path source = toAbsolutePath(sourcePath);
        Path dest = toAbsolutePath(destPath);

        if (!Files.exists(source)) {
            throw new FileSystemException("Source not found: " + sourcePath);
        }

        if (Files.isDirectory(dest)) {
            dest = dest.resolve(source.getFileName());
        }

        if (Files.isDirectory(source)) {
            if (!recursive) {
                throw new FileSystemException("Cannot copy directory without recursive flag (-r): " + sourcePath);
            }
            copyRecursive(source, dest);
        } else {
            try {
                if (dest.getParent() != null && !Files.exists(dest.getParent())) {
                    Files.createDirectories(dest.getParent());
                }
                Files.copy(source, dest, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new FileSystemException("Failed to copy file: " + e.getMessage(), e);
            }
        }
    }

    private void copyRecursive(Path source, Path dest) throws FileSystemException {
        try {
            Files.walkFileTree(source, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                    Path relative = source.relativize(dir);
                    Path targetDir = dest.resolve(relative);
                    if (!Files.exists(targetDir)) {
                        Files.createDirectories(targetDir);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Path relative = source.relativize(file);
                    Path targetFile = dest.resolve(relative);
                    Files.copy(file, targetFile, StandardCopyOption.REPLACE_EXISTING);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new FileSystemException("Failed to copy directory recursively: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void move(String sourcePath, String destPath) throws FileSystemException {
        Path source = toAbsolutePath(sourcePath);
        Path dest = toAbsolutePath(destPath);

        if (!Files.exists(source)) {
            throw new FileSystemException("Source not found: " + sourcePath);
        }

        if (Files.isDirectory(dest)) {
            dest = dest.resolve(source.getFileName());
        }

        try {
            if (dest.getParent() != null && !Files.exists(dest.getParent())) {
                Files.createDirectories(dest.getParent());
            }
            Files.move(source, dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new FileSystemException("Failed to move: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized List<FSNodeInfo> search(String query, String startPath) throws FileSystemException {
        Path start = (startPath == null || startPath.trim().isEmpty()) ? currentDirectory : toAbsolutePath(startPath);
        if (!Files.exists(start)) {
            throw new FileSystemException("Start path not found: " + startPath);
        }

        List<FSNodeInfo> results = new ArrayList<>();
        String queryLower = query.toLowerCase();

        try (Stream<Path> stream = Files.walk(start)) {
            stream.forEach(p -> {
                if (p.getFileName() != null && p.getFileName().toString().toLowerCase().contains(queryLower)) {
                    results.add(createNodeInfo(p));
                }
            });
        } catch (IOException e) {
            throw new FileSystemException("Search error: " + e.getMessage(), e);
        }

        return results;
    }

    @Override
    public synchronized FSNodeInfo getInfo(String path) throws FileSystemException {
        Path target = toAbsolutePath(path);
        if (!Files.exists(target)) {
            throw new FileSystemException("Path not found: " + path);
        }
        return createNodeInfo(target);
    }

    @Override
    public synchronized String getTree(String path, int maxDepth) throws FileSystemException {
        Path root = (path == null || path.trim().isEmpty()) ? currentDirectory : toAbsolutePath(path);
        if (!Files.exists(root)) {
            throw new FileSystemException("Path not found: " + path);
        }

        StringBuilder sb = new StringBuilder();
        sb.append(root.getFileName() != null ? root.getFileName().toString() : root.toString()).append("\n");
        if (Files.isDirectory(root)) {
            buildTreeRecursive(root, sb, "", 1, maxDepth <= 0 ? Integer.MAX_VALUE : maxDepth);
        }
        return sb.toString();
    }

    private void buildTreeRecursive(Path dir, StringBuilder sb, String prefix, int currentDepth, int maxDepth) {
        if (currentDepth > maxDepth) {
            return;
        }

        List<Path> entries = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                entries.add(p);
            }
        } catch (IOException e) {
            return;
        }

        entries.sort((a, b) -> {
            boolean aDir = Files.isDirectory(a);
            boolean bDir = Files.isDirectory(b);
            if (aDir != bDir) return aDir ? -1 : 1;
            return a.getFileName().toString().compareToIgnoreCase(b.getFileName().toString());
        });

        for (int i = 0; i < entries.size(); i++) {
            Path entry = entries.get(i);
            boolean isLast = (i == entries.size() - 1);
            boolean isDir = Files.isDirectory(entry);

            sb.append(prefix)
              .append(isLast ? "\\-- " : "+-- ")
              .append(entry.getFileName().toString())
              .append(isDir ? "/" : "")
              .append("\n");

            if (isDir) {
                buildTreeRecursive(entry, sb, prefix + (isLast ? "    " : "|   "), currentDepth + 1, maxDepth);
            }
        }
    }

    @Override
    public synchronized long getDiskUsage(String path) throws FileSystemException {
        Path target = toAbsolutePath(path);
        if (!Files.exists(target)) {
            throw new FileSystemException("Path not found: " + path);
        }

        if (!Files.isDirectory(target)) {
            try {
                return Files.size(target);
            } catch (IOException e) {
                return 0;
            }
        }

        try (Stream<Path> stream = Files.walk(target)) {
            return stream.filter(Files::isRegularFile)
                         .mapToLong(p -> {
                             try {
                                 return Files.size(p);
                             } catch (IOException e) {
                                 return 0L;
                             }
                         }).sum();
        } catch (IOException e) {
            throw new FileSystemException("Failed to calculate disk usage: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized boolean exists(String path) {
        return Files.exists(toAbsolutePath(path));
    }

    @Override
    public synchronized boolean isDirectory(String path) {
        return Files.isDirectory(toAbsolutePath(path));
    }

    @Override
    public String resolvePath(String path) {
        return toAbsolutePath(path).toString();
    }

    private Path toAbsolutePath(String path) {
        if (path == null || path.trim().isEmpty()) {
            return currentDirectory;
        }
        Path p = Paths.get(path);
        if (p.isAbsolute()) {
            return p.normalize();
        }
        return currentDirectory.resolve(p).normalize();
    }

    private FSNodeInfo createNodeInfo(Path path) {
        String name = path.getFileName() != null ? path.getFileName().toString() : path.toString();
        boolean isDir = Files.isDirectory(path);
        long size = 0;
        long modified = 0;
        long created = 0;
        boolean hidden = false;

        try {
            BasicFileAttributes attrs = Files.readAttributes(path, BasicFileAttributes.class);
            size = attrs.size();
            modified = attrs.lastModifiedTime().toMillis();
            created = attrs.creationTime().toMillis();
            hidden = Files.isHidden(path) || name.startsWith(".");
        } catch (IOException ignored) {
        }

        return new FSNodeInfo(
                name,
                path.toAbsolutePath().normalize().toString(),
                isDir,
                size,
                modified,
                created,
                Files.isReadable(path),
                Files.isWritable(path),
                Files.isExecutable(path),
                hidden
        );
    }
}
