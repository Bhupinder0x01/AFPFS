package com.filesystem.core;

public abstract class FSNode {
    private String name;
    private FSDirectory parent;
    private final long createdAt;
    private long modifiedAt;
    private boolean readOnly;
    private boolean hidden;

    public FSNode(String name, FSDirectory parent) {
        // The virtual root is the only node allowed an empty name; it has no parent.
        this.name = parent == null ? (name == null ? "" : name) : validateName(name);
        this.parent = parent;
        this.createdAt = System.currentTimeMillis();
        this.modifiedAt = this.createdAt;
        this.readOnly = false;
        this.hidden = this.name.startsWith(".");
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = validateName(name);
        this.hidden = this.name.startsWith(".");
        this.modifiedAt = System.currentTimeMillis();
    }

    /**
     * A node name is a single path segment. Without this guard a name containing a
     * separator would corrupt {@link #getFullPath()} and the parent's child lookup key.
     */
    private static String validateName(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Node name must not be null");
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Node name must not be empty");
        }
        if (trimmed.indexOf('/') >= 0 || trimmed.indexOf('\\') >= 0) {
            throw new IllegalArgumentException("Node name must not contain a path separator: " + name);
        }
        if (trimmed.equals(".")) {
            throw new IllegalArgumentException("Node name must not be '.': " + name);
        }
        return trimmed;
    }

    public FSDirectory getParent() {
        return parent;
    }

    public void setParent(FSDirectory parent) {
        this.parent = parent;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getModifiedAt() {
        return modifiedAt;
    }

    public void setModifiedAt(long modifiedAt) {
        this.modifiedAt = modifiedAt;
    }

    public void touch() {
        this.modifiedAt = System.currentTimeMillis();
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
    }

    public boolean isHidden() {
        return hidden;
    }

    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    public String getFullPath() {
        if (parent == null) {
            return "/";
        }
        String parentPath = parent.getFullPath();
        if (parentPath.equals("/")) {
            return "/" + name;
        }
        return parentPath + "/" + name;
    }

    public abstract boolean isDirectory();

    public abstract long getSize();

    public abstract FSNodeInfo toInfo();
}
