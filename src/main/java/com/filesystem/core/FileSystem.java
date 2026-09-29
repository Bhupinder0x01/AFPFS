package com.filesystem.core;

import java.util.List;

public interface FileSystem {
    String getFileSystemType();

    String getCurrentDirectory();

    void changeDirectory(String path) throws FileSystemException;

    List<FSNodeInfo> listDirectory(String path, boolean showHidden) throws FileSystemException;

    void makeDirectory(String path, boolean createParents) throws FileSystemException;

    void createFile(String path) throws FileSystemException;

    void writeFile(String path, String content, boolean append) throws FileSystemException;

    String readFile(String path) throws FileSystemException;

    void writeBytes(String path, byte[] data) throws FileSystemException;

    byte[] readBytes(String path) throws FileSystemException;

    void delete(String path, boolean recursive) throws FileSystemException;

    void copy(String sourcePath, String destPath, boolean recursive) throws FileSystemException;

    void move(String sourcePath, String destPath) throws FileSystemException;

    List<FSNodeInfo> search(String query, String startPath) throws FileSystemException;

    FSNodeInfo getInfo(String path) throws FileSystemException;

    String getTree(String path, int maxDepth) throws FileSystemException;

    long getDiskUsage(String path) throws FileSystemException;

    boolean exists(String path);

    boolean isDirectory(String path);

    String resolvePath(String path);
}
