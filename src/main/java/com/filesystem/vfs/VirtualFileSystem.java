package com.filesystem.vfs;

import com.filesystem.core.*;

import java.util.*;

public class VirtualFileSystem implements FileSystem {
    private final FSDirectory root;
    private FSDirectory currentDirectory;

    public VirtualFileSystem() {
        this(true);
    }

    public VirtualFileSystem(boolean populateDemoData) {
        this.root = new FSDirectory("", null);
        this.currentDirectory = this.root;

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
                    "- Implement a CLI shell for AFPFS\n",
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
                    throw new FileSystemException("Directory already exists: " + path);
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

        if (sourceNode.isDirectory() && !recursive) {
            throw new FileSystemException("Cannot copy directory without recursive flag (-r): " + sourcePath);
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

    @Override
    public synchronized void move(String sourcePath, String destPath) throws FileSystemException {
        copy(sourcePath, destPath, true);
        delete(sourcePath, true);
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
