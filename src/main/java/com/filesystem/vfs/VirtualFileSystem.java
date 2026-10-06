package com.filesystem.vfs;

import com.filesystem.core.*;

import java.util.*;

public class VirtualFileSystem implements FileSystem, TrashAware {

    /** Hidden by design: it starts with '.' so {@code ls} omits it and {@code ls -a} shows it. */
    public static final String TRASH_DIRECTORY = ".trash";

    private final FSDirectory root;
    private final TrashBin trashBin;
    private FSDirectory currentDirectory;

    public VirtualFileSystem() {
        this(true);
    }

    public VirtualFileSystem(boolean populateDemoData) {
        this(populateDemoData, new TrashBin());
    }

    public VirtualFileSystem(boolean populateDemoData, TrashBin trashBin) {
        this.root = new FSDirectory("", null);
        this.currentDirectory = this.root;
        // Assigned before setupDemoData(): that call is virtual-dispatch reachable from
        // the constructor, so every field it touches must already be initialised.
        this.trashBin = trashBin != null ? trashBin : new TrashBin();

        if (populateDemoData) {
            setupDemoData();
        }
    }

    private void setupDemoData() {
        try {
            makeDirectory("/home/user/documents", true);
            makeDirectory("/home/user/projects", true);
            makeDirectory("/system", true);

            writeFile("/README.txt",
                    "Welcome to AFPFS (Advanced File Processing File System)!\n" +
                    "========================================================\n" +
                    "This is an in-memory virtual storage demonstration for AFPFS.\n" +
                    "Try commands: ls, cd, mkdir, touch, write, cat, cp, mv, rm, tree, find, du, stat, upload, download.\n",
                    false);

            writeFile("/home/user/documents/notes.txt",
                    "- Study OS file systems (FAT32, NTFS, ext4, APFS)\n" +
                    "- Practice Java NIO and OOP file abstractions\n" +
                    "- Implement CLI and GUI for AFPFS\n",
                    false);

            writeFile("/home/user/projects/HelloWorld.java",
                    "public class HelloWorld {\n" +
                    "    public static void main(String[] args) {\n" +
                    "        System.out.println(\"Hello from AFPFS!\");\n" +
                    "    }\n" +
                    "}\n",
                    false);

            writeFile("/system/config.properties",
                    "# AFPFS Virtual Storage Configuration\n" +
                    "version=1.0.0\n" +
                    "system=AFPFS\n" +
                    "inMemory=true\n",
                    false);

            changeDirectory("/home/user");
        } catch (FileSystemException ignored) {
        }
    }

    @Override
    public String getFileSystemType() {
        return "AFPFS Virtual Storage (In-Memory)";
    }

    @Override
    public synchronized String getCurrentDirectory() {
        return currentDirectory.getFullPath();
    }

    @Override
    public synchronized void changeDirectory(String path) throws FileSystemException {
        if (path == null || path.trim().isEmpty() || path.equals("~")) {
            FSNode userHome = resolveNode("/home/user");
            if (userHome instanceof FSDirectory dir) {
                currentDirectory = dir;
                return;
            }
            currentDirectory = root;
            return;
        }

        FSNode target = resolveNode(path);
        if (target == null) {
            throw new FileSystemException("Directory not found: " + path);
        }
        if (!target.isDirectory()) {
            throw new FileSystemException("Not a directory: " + path);
        }
        currentDirectory = (FSDirectory) target;
    }

    @Override
    public synchronized List<FSNodeInfo> listDirectory(String path, boolean showHidden) throws FileSystemException {
        FSDirectory dir;
        if (path == null || path.trim().isEmpty()) {
            dir = currentDirectory;
        } else {
            FSNode node = resolveNode(path);
            if (node == null) {
                throw new FileSystemException("Path not found: " + path);
            }
            if (!node.isDirectory()) {
                throw new FileSystemException("Not a directory: " + path);
            }
            dir = (FSDirectory) node;
        }

        List<FSNodeInfo> result = new ArrayList<>();
        for (FSNode child : dir.getChildren()) {
            if (!showHidden && child.isHidden()) {
                continue;
            }
            result.add(child.toInfo());
        }
        return result;
    }

    @Override
    public synchronized void makeDirectory(String path, boolean createParents) throws FileSystemException {
        if (path == null || path.trim().isEmpty()) {
            throw new FileSystemException("Invalid directory path");
        }

        List<String> segments = splitPath(normalizePath(resolvePath(path)));
        if (segments.isEmpty()) {
            throw new FileSystemException("Cannot recreate root directory");
        }

        FSDirectory current = root;
        for (int i = 0; i < segments.size(); i++) {
            String seg = segments.get(i);
            FSNode child = current.getChild(seg);

            if (child == null) {
                if (i == segments.size() - 1 || createParents) {
                    FSDirectory newDir = new FSDirectory(seg, current);
                    current.addChild(newDir);
                    current = newDir;
                } else {
                    throw new FileSystemException("Parent directory does not exist: " + seg);
                }
            } else if (child.isDirectory()) {
                if (i == segments.size() - 1) {
                    // POSIX: `mkdir -p` on an existing directory succeeds. Without this
                    // guard, unzip -d and restore both failed on directories they merely
                    // needed to exist.
                    if (!createParents) {
                        throw new FileSystemException("Directory already exists: " + path);
                    }
                    return;
                }
                current = (FSDirectory) child;
            } else {
                throw new FileSystemException("Path element is a file, not a directory: " + seg);
            }
        }
    }

    @Override
    public synchronized void createFile(String path) throws FileSystemException {
        writeFile(path, "", false);
    }

    @Override
    public synchronized void writeFile(String path, String content, boolean append) throws FileSystemException {
        if (path == null || path.trim().isEmpty()) {
            throw new FileSystemException("Invalid file path");
        }

        String normalized = normalizePath(resolvePath(path));
        List<String> segments = splitPath(normalized);
        if (segments.isEmpty()) {
            throw new FileSystemException("Cannot write to root as file");
        }

        String fileName = segments.get(segments.size() - 1);
        List<String> parentSegments = segments.subList(0, segments.size() - 1);

        FSDirectory parentDir = navigateToDirectory(parentSegments);
        if (parentDir == null) {
            throw new FileSystemException("Parent directory does not exist for: " + path);
        }

        FSNode existing = parentDir.getChild(fileName);
        if (existing != null) {
            if (existing.isDirectory()) {
                throw new FileSystemException("Target is a directory: " + path);
            }
            FSFile file = (FSFile) existing;
            if (append) {
                file.appendText(content);
            } else {
                file.setTextContent(content);
            }
        } else {
            FSFile newFile = new FSFile(fileName, parentDir, content);
            parentDir.addChild(newFile);
        }
    }

    @Override
    public synchronized String readFile(String path) throws FileSystemException {
        FSNode node = resolveNode(path);
        if (node == null) {
            throw new FileSystemException("File not found: " + path);
        }
        if (node.isDirectory()) {
            throw new FileSystemException("Cannot read directory as file: " + path);
        }
        return ((FSFile) node).getTextContent();
    }

    @Override
    public synchronized void writeBytes(String path, byte[] data) throws FileSystemException {
        if (path == null || path.trim().isEmpty()) {
            throw new FileSystemException("Invalid file path");
        }

        String normalized = normalizePath(resolvePath(path));
        List<String> segments = splitPath(normalized);
        if (segments.isEmpty()) {
            throw new FileSystemException("Cannot write to root as file");
        }

        String fileName = segments.get(segments.size() - 1);
        List<String> parentSegments = segments.subList(0, segments.size() - 1);

        FSDirectory parentDir = navigateToDirectory(parentSegments);
        if (parentDir == null) {
            throw new FileSystemException("Parent directory does not exist for: " + path);
        }

        FSNode existing = parentDir.getChild(fileName);
        if (existing != null) {
            if (existing.isDirectory()) {
                throw new FileSystemException("Target is a directory: " + path);
            }
            FSFile file = (FSFile) existing;
            file.setContent(data);
        } else {
            FSFile newFile = new FSFile(fileName, parentDir, data);
            parentDir.addChild(newFile);
        }
    }

    @Override
    public synchronized byte[] readBytes(String path) throws FileSystemException {
        FSNode node = resolveNode(path);
        if (node == null) {
            throw new FileSystemException("File not found: " + path);
        }
        if (node.isDirectory()) {
            throw new FileSystemException("Cannot read directory as file: " + path);
        }
        return ((FSFile) node).getContent();
    }

    @Override
    public synchronized void delete(String path, boolean recursive) throws FileSystemException {
        if (path == null || path.trim().isEmpty()) {
            throw new FileSystemException("Invalid path");
        }
        String normalized = normalizePath(resolvePath(path));
        if (normalized.equals("/")) {
            throw new FileSystemException("Cannot delete root directory");
        }

        FSNode target = resolveNode(normalized);
        if (target == null) {
            throw new FileSystemException("Path not found: " + path);
        }

        String currentPath = currentDirectory.getFullPath();
        if (currentPath.equals(target.getFullPath()) || currentPath.startsWith(target.getFullPath() + "/")) {
            throw new FileSystemException("Cannot delete current working directory or its ancestor: " + path);
        }

        if (target.isDirectory()) {
            FSDirectory dir = (FSDirectory) target;
            if (!recursive && dir.getChildCount() > 0) {
                throw new FileSystemException("Directory is not empty: " + path + ". Use recursive delete flag (-r).");
            }
        }

        FSDirectory parent = target.getParent();
        if (parent != null) {
            parent.removeChild(target.getName());
        }
    }

    @Override
    public synchronized void copy(String sourcePath, String destPath, boolean recursive) throws FileSystemException {
        FSNode sourceNode = resolveNode(sourcePath);
        if (sourceNode == null) {
            throw new FileSystemException("Source not found: " + sourcePath);
        }

        String normDest = normalizePath(resolvePath(destPath));
        FSNode destNode = resolveNode(normDest);

        FSDirectory targetParent;
        String targetName;

        if (destNode != null && destNode.isDirectory()) {
            targetParent = (FSDirectory) destNode;
            targetName = sourceNode.getName();
        } else {
            List<String> segments = splitPath(normDest);
            if (segments.isEmpty()) {
                throw new FileSystemException("Invalid destination path");
            }
            targetName = segments.get(segments.size() - 1);
            List<String> parentSegments = segments.subList(0, segments.size() - 1);
            targetParent = navigateToDirectory(parentSegments);
            if (targetParent == null) {
                throw new FileSystemException("Destination parent directory not found");
            }
        }

        if (sourceNode.isDirectory()) {
            if (!recursive) {
                throw new FileSystemException("Cannot copy directory without recursive flag (-r): " + sourcePath);
            }
            // Without this, `cp -r d d` resolves dest to d/d and copies into the tree
            // it is still walking, recursing forever.
            if (sourceNode == targetParent || isInside(sourceNode, targetParent)) {
                throw new FileSystemException("Cannot copy a directory into itself: " + sourcePath);
            }
        }

        copyNodeRecursive(sourceNode, targetParent, targetName);
    }

    private void copyNodeRecursive(FSNode source, FSDirectory targetParent, String newName) throws FileSystemException {
        if (source.isDirectory()) {
            FSDirectory srcDir = (FSDirectory) source;
            FSDirectory newDir;
            FSNode existing = targetParent.getChild(newName);
            if (existing != null) {
                if (!existing.isDirectory()) {
                    throw new FileSystemException("Target already exists and is a file: " + newName);
                }
                newDir = (FSDirectory) existing;
            } else {
                newDir = new FSDirectory(newName, targetParent);
                targetParent.addChild(newDir);
            }

            for (FSNode child : srcDir.getChildren()) {
                copyNodeRecursive(child, newDir, child.getName());
            }
        } else {
            FSFile srcFile = (FSFile) source;
            FSNode existing = targetParent.getChild(newName);
            if (existing != null) {
                if (existing.isDirectory()) {
                    throw new FileSystemException("Target already exists and is a directory: " + newName);
                }
                ((FSFile) existing).setContent(srcFile.getContent());
            } else {
                FSFile newFile = new FSFile(newName, targetParent, srcFile.getContent());
                targetParent.addChild(newFile);
            }
        }
    }

    /**
     * A move is a reparent, not a copy-then-delete. The old copy/delete version lost
     * data whenever source and destination resolved to the same node: the copy
     * succeeded, then the delete removed the only surviving copy.
     */
    @Override
    public synchronized void move(String sourcePath, String destPath) throws FileSystemException {
        if (sourcePath == null || sourcePath.trim().isEmpty()) {
            throw new FileSystemException("Invalid source path");
        }

        FSNode sourceNode = resolveNode(sourcePath);
        if (sourceNode == null) {
            throw new FileSystemException("Source not found: " + sourcePath);
        }

        FSDirectory oldParent = sourceNode.getParent();
        if (oldParent == null) {
            throw new FileSystemException("Cannot move the root directory");
        }

        String normDest = normalizePath(resolvePath(destPath));
        FSNode destNode = resolveNode(normDest);

        FSDirectory newParent;
        String newName;

        if (destNode == sourceNode) {
            // `mv a a` is a successful no-op, exactly like POSIX mv.
            return;
        }

        if (destNode != null && destNode.isDirectory()) {
            newParent = (FSDirectory) destNode;
            newName = sourceNode.getName();
        } else {
            List<String> segments = splitPath(normDest);
            if (segments.isEmpty()) {
                throw new FileSystemException("Cannot move onto the root directory");
            }
            newName = segments.get(segments.size() - 1);
            List<String> parentSegments = segments.subList(0, segments.size() - 1);
            newParent = navigateToDirectory(parentSegments);
            if (newParent == null) {
                throw new FileSystemException("Destination parent directory not found: " + destPath);
            }
        }

        if (sourceNode.isDirectory()
                && (newParent == sourceNode || isInside(sourceNode, newParent))) {
            throw new FileSystemException("Cannot move a directory into itself: " + sourcePath);
        }

        validateSegmentName(newName);
        if (newParent.getChild(newName) != null) {
            throw new FileSystemException("Destination already exists: " + normDest);
        }

        String oldName = sourceNode.getName();
        if (oldParent == newParent && oldName.equals(newName)) {
            return;
        }

        oldParent.removeChild(oldName);
        try {
            sourceNode.setName(newName);
            newParent.addChild(sourceNode);
        } catch (RuntimeException e) {
            // Never leave the node orphaned by a failed rename.
            oldParent.addChild(sourceNode);
            sourceNode.setName(oldName);
            throw new FileSystemException("Move failed: " + e.getMessage());
        }
    }

    /** True when {@code candidate} sits anywhere below {@code ancestor}. */
    private static boolean isInside(FSNode ancestor, FSNode candidate) {
        FSNode current = candidate;
        while (current != null) {
            if (current == ancestor) {
                return true;
            }
            current = current.getParent();
        }
        return false;
    }

    private static void validateSegmentName(String name) throws FileSystemException {
        if (name == null || name.trim().isEmpty()) {
            throw new FileSystemException("Invalid name: " + name);
        }
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) {
            throw new FileSystemException("Name must not contain a path separator: " + name);
        }
        if (name.equals(".") || name.equals("..")) {
            throw new FileSystemException("Invalid name: " + name);
        }
    }

    @Override
    public String getTrashBackendId() {
        return TrashBin.VFS_BACKEND;
    }

    @Override
    public TrashBin getTrashBin() {
        return trashBin;
    }

    @Override
    public synchronized TrashEntry moveToTrash(String path) throws FileSystemException {
        if (path == null || path.trim().isEmpty()) {
            throw new FileSystemException("Invalid path");
        }

        String normalized = normalizePath(resolvePath(path));
        if (normalized.equals("/")) {
            throw new FileSystemException("Cannot trash the root directory");
        }

        FSNode target = resolveNode(normalized);
        if (target == null) {
            throw new FileSystemException("Path not found: " + path);
        }

        String targetFullPath = target.getFullPath();
        if (isInside(ensureTrashDirectory(), target) || targetFullPath.equals("/" + TRASH_DIRECTORY)) {
            throw new FileSystemException("Item is already in the trash: " + path);
        }

        String currentPath = currentDirectory.getFullPath();
        if (currentPath.equals(targetFullPath) || currentPath.startsWith(targetFullPath + "/")) {
            throw new FileSystemException("Cannot trash current working directory or its ancestor: " + path);
        }

        FSDirectory oldParent = target.getParent();
        if (oldParent == null) {
            throw new FileSystemException("Cannot trash the root directory");
        }

        FSDirectory trash = ensureTrashDirectory();
        String originalName = target.getName();
        long size = target.getSize();
        boolean isDirectory = target.isDirectory();
        String id = trashBin.nextId(TrashBin.VFS_BACKEND);
        String trashName = uniqueTrashName(trash, originalName, id);

        oldParent.removeChild(originalName);
        try {
            target.setName(trashName);
            trash.addChild(target);
        } catch (RuntimeException e) {
            oldParent.addChild(target);
            target.setName(originalName);
            throw new FileSystemException("Failed to trash item: " + e.getMessage());
        }

        TrashEntry entry = new TrashEntry(id, originalName, targetFullPath, trashName,
                isDirectory, size, System.currentTimeMillis());
        trashBin.add(entry);
        return entry;
    }

    @Override
    public synchronized String restore(String trashId, String targetPath) throws FileSystemException {
        TrashEntry entry = trashBin.get(trashId);
        if (entry == null) {
            throw new FileSystemException("No trash entry with id: " + trashId);
        }
        if (!entry.getId().startsWith(TrashBin.VFS_BACKEND + "#")) {
            throw new FileSystemException("Trash entry " + trashId + " belongs to "
                    + entry.getId().split("#")[0] + " storage. Switch mode to restore it.");
        }

        FSDirectory trash = ensureTrashDirectory();
        FSNode node = trash.getChild(entry.getTrashName());
        if (node == null) {
            trashBin.remove(trashId);
            throw new FileSystemException("Trashed payload no longer exists: " + trashId);
        }

        String restoreName;
        String restoreDirPath;

        if (targetPath == null || targetPath.trim().isEmpty()) {
            restoreName = entry.getOriginalName();
            restoreDirPath = parentPathOf(entry.getOriginalPath());
        } else {
            String normalizedDest = normalizePath(resolvePath(targetPath));
            FSNode destNode = resolveNode(normalizedDest);
            if (destNode != null && destNode.isDirectory()) {
                restoreName = entry.getOriginalName();
                restoreDirPath = normalizedDest;
            } else {
                List<String> segments = splitPath(normalizedDest);
                if (segments.isEmpty()) {
                    throw new FileSystemException("Cannot restore onto the root directory");
                }
                restoreName = segments.get(segments.size() - 1);
                restoreDirPath = "/" + String.join("/", segments.subList(0, segments.size() - 1));
            }
        }

        validateSegmentName(restoreName);

        FSNode restoreDir = resolveNode(restoreDirPath);
        if (restoreDir == null) {
            // The original directory was deleted after the item was trashed; recreate it.
            makeDirectory(restoreDirPath, true);
            restoreDir = resolveNode(restoreDirPath);
        }
        if (!(restoreDir instanceof FSDirectory dir)) {
            throw new FileSystemException("Restore target is not a directory: " + restoreDirPath);
        }
        if (isInside(node, dir)) {
            throw new FileSystemException("Cannot restore a directory inside itself");
        }

        FSNode clash = dir.getChild(restoreName);
        if (clash != null) {
            throw new TrashBin.CollisionException(
                    "Cannot restore: name already exists at " + clash.getFullPath()
                            + ". Restore with a new name using --as <name>.",
                    suggestFreeName(dir, restoreName));
        }

        String payloadName = node.getName();
        trash.removeChild(payloadName);
        try {
            node.setName(restoreName);
            dir.addChild(node);
        } catch (RuntimeException e) {
            trash.removeChild(payloadName);
            node.setName(payloadName);
            trash.addChild(node);
            throw new FileSystemException("Restore failed: " + e.getMessage());
        }

        trashBin.remove(trashId);
        return node.getFullPath();
    }

    @Override
    public synchronized void purgeEntry(String trashId) throws FileSystemException {
        TrashEntry entry = trashBin.get(trashId);
        if (entry == null) {
            throw new FileSystemException("No trash entry with id: " + trashId);
        }
        if (!entry.getId().startsWith(TrashBin.VFS_BACKEND + "#")) {
            throw new FileSystemException("Trash entry " + trashId + " belongs to "
                    + entry.getId().split("#")[0] + " storage. Switch mode to purge it.");
        }

        FSDirectory trash = ensureTrashDirectory();
        FSNode node = trash.getChild(entry.getTrashName());
        if (node != null) {
            trash.removeChild(entry.getTrashName());
        }
        trashBin.remove(trashId);
    }

    @Override
    public synchronized int purgeAll() throws FileSystemException {
        FSDirectory trash = ensureTrashDirectory();
        // Each ledger entry corresponds to exactly one payload, so counting both would
        // report twice the real number of purged items. The ledger is the user-facing
        // count; payload leftovers (entries evicted from the ledger earlier) go quietly.
        int purged = trashBin.removeBackend(TrashBin.VFS_BACKEND);
        for (FSNode child : trash.getChildren()) {
            trash.removeChild(child.getName());
        }
        return purged;
    }

    private FSDirectory ensureTrashDirectory() throws FileSystemException {
        FSNode existing = root.getChild(TRASH_DIRECTORY);
        if (existing instanceof FSDirectory dir) {
            return dir;
        }
        if (existing != null) {
            throw new FileSystemException("/" + TRASH_DIRECTORY + " exists but is a file, not a directory");
        }
        FSDirectory trash = new FSDirectory(TRASH_DIRECTORY, root);
        root.addChild(trash);
        return trash;
    }

    /**
     * Trash names must be unique or two items with the same name would overwrite each
     * other and only one could ever be restored.
     */
    private static String uniqueTrashName(FSDirectory trash, String originalName, String id) {
        if (!trash.hasChild(originalName)) {
            return originalName;
        }
        String suffix = id.replace('#', '_');
        String candidate = originalName + "__" + suffix;
        int extra = 1;
        while (trash.hasChild(candidate)) {
            candidate = originalName + "_" + extra++ + "__" + suffix;
        }
        return candidate;
    }

    private static String suggestFreeName(FSDirectory dir, String name) {
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; i < 1000; i++) {
            String candidate = base + "_restored" + (i == 1 ? "" : i) + ext;
            if (!dir.hasChild(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static String parentPathOf(String fullPath) {
        int lastSlash = fullPath.lastIndexOf('/');
        return lastSlash <= 0 ? "/" : fullPath.substring(0, lastSlash);
    }

    @Override
    public synchronized List<FSNodeInfo> search(String query, String startPath) throws FileSystemException {
        String base = (startPath == null || startPath.trim().isEmpty()) ? currentDirectory.getFullPath() : startPath;
        FSNode startNode = resolveNode(base);
        if (startNode == null) {
            throw new FileSystemException("Start path not found: " + base);
        }

        List<FSNodeInfo> results = new ArrayList<>();
        searchRecursive(startNode, query.toLowerCase(), results);
        return results;
    }

    private void searchRecursive(FSNode node, String queryLower, List<FSNodeInfo> results) {
        if (node.getName().toLowerCase().contains(queryLower)) {
            results.add(node.toInfo());
        }
        if (node.isDirectory()) {
            for (FSNode child : ((FSDirectory) node).getChildren()) {
                searchRecursive(child, queryLower, results);
            }
        }
    }

    @Override
    public synchronized FSNodeInfo getInfo(String path) throws FileSystemException {
        FSNode node = resolveNode(path);
        if (node == null) {
            throw new FileSystemException("Path not found: " + path);
        }
        return node.toInfo();
    }

    @Override
    public synchronized String getTree(String path, int maxDepth) throws FileSystemException {
        String targetPath = (path == null || path.trim().isEmpty()) ? currentDirectory.getFullPath() : path;
        FSNode node = resolveNode(targetPath);
        if (node == null) {
            throw new FileSystemException("Path not found: " + targetPath);
        }

        StringBuilder sb = new StringBuilder();
        sb.append(node.getName().isEmpty() ? "/" : node.getName()).append("\n");
        if (node.isDirectory()) {
            buildTreeRecursive((FSDirectory) node, sb, "", 1, maxDepth <= 0 ? Integer.MAX_VALUE : maxDepth);
        }
        return sb.toString();
    }

    private void buildTreeRecursive(FSDirectory dir, StringBuilder sb, String prefix, int currentDepth, int maxDepth) {
        if (currentDepth > maxDepth) {
            return;
        }
        List<FSNode> children = dir.getChildren();
        for (int i = 0; i < children.size(); i++) {
            FSNode child = children.get(i);
            boolean isLast = (i == children.size() - 1);
            sb.append(prefix)
              .append(isLast ? "\\-- " : "+-- ")
              .append(child.getName())
              .append(child.isDirectory() ? "/" : "")
              .append("\n");

            if (child.isDirectory()) {
                buildTreeRecursive((FSDirectory) child, sb, prefix + (isLast ? "    " : "|   "), currentDepth + 1, maxDepth);
            }
        }
    }

    @Override
    public synchronized long getDiskUsage(String path) throws FileSystemException {
        FSNode node = resolveNode(path);
        if (node == null) {
            throw new FileSystemException("Path not found: " + path);
        }
        return node.getSize();
    }

    @Override
    public synchronized boolean exists(String path) {
        return resolveNode(path) != null;
    }

    @Override
    public synchronized boolean isDirectory(String path) {
        FSNode node = resolveNode(path);
        return node != null && node.isDirectory();
    }

    @Override
    public String resolvePath(String path) {
        if (path == null || path.trim().isEmpty()) {
            return currentDirectory.getFullPath();
        }
        path = path.trim().replace('\\', '/');
        if (path.startsWith("/")) {
            return normalizePath(path);
        }
        String current = currentDirectory.getFullPath();
        if (current.equals("/")) {
            return normalizePath("/" + path);
        }
        return normalizePath(current + "/" + path);
    }

    private String normalizePath(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        String[] parts = path.split("/");
        Deque<String> stack = new ArrayDeque<>();
        for (String part : parts) {
            if (part.isEmpty() || part.equals(".")) {
                continue;
            }
            if (part.equals("..")) {
                if (!stack.isEmpty()) {
                    stack.removeLast();
                }
            } else {
                stack.addLast(part);
            }
        }
        if (stack.isEmpty()) {
            return "/";
        }
        StringBuilder sb = new StringBuilder();
        for (String seg : stack) {
            sb.append("/").append(seg);
        }
        return sb.toString();
    }

    private List<String> splitPath(String normalizedPath) {
        List<String> list = new ArrayList<>();
        for (String part : normalizedPath.split("/")) {
            if (!part.isEmpty()) {
                list.add(part);
            }
        }
        return list;
    }

    private FSNode resolveNode(String path) {
        String normalized = normalizePath(resolvePath(path));
        if (normalized.equals("/")) {
            return root;
        }

        List<String> segments = splitPath(normalized);
        FSNode current = root;
        for (String seg : segments) {
            if (!(current instanceof FSDirectory dir)) {
                return null;
            }
            current = dir.getChild(seg);
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    private FSDirectory navigateToDirectory(List<String> segments) {
        FSDirectory current = root;
        for (String seg : segments) {
            FSNode child = current.getChild(seg);
            if (child == null || !child.isDirectory()) {
                return null;
            }
            current = (FSDirectory) child;
        }
        return current;
    }
}
