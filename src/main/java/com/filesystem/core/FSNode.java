package com.filesystem.core;

public abstract class FSNode {
    private String name;
    private FSDirectory parent;
    private final long createdAt;
    private long modifiedAt;
    private boolean readOnly;
    private boolean hidden;

    public FSNode(String name, FSDirectory parent) {
        this.name = name;
        this.parent = parent;
        this.createdAt = System.currentTimeMillis();
        this.modifiedAt = this.createdAt;
        this.readOnly = false;
        this.hidden = name.startsWith(".");
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        this.hidden = name.startsWith(".");
        this.modifiedAt = System.currentTimeMillis();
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
