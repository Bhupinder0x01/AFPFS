package com.filesystem.core;

import java.util.*;

public class FSDirectory extends FSNode {
    private final Map<String, FSNode> children;

    public FSDirectory(String name, FSDirectory parent) {
        super(name, parent);
        this.children = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    }

    public synchronized void addChild(FSNode node) throws FileSystemException {
        if (isReadOnly()) {
            throw new FileSystemException("Directory is read-only: " + getName());
        }
        if (children.containsKey(node.getName())) {
            throw new FileSystemException("Item already exists with name: " + node.getName());
        }
        node.setParent(this);
        children.put(node.getName(), node);
        setModifiedAt(System.currentTimeMillis());
    }

    public synchronized FSNode removeChild(String name) throws FileSystemException {
        if (isReadOnly()) {
            throw new FileSystemException("Directory is read-only: " + getName());
        }
        FSNode removed = children.remove(name);
        if (removed != null) {
            removed.setParent(null);
            setModifiedAt(System.currentTimeMillis());
        }
        return removed;
    }

    public synchronized FSNode getChild(String name) {
        return children.get(name);
    }

    public synchronized boolean hasChild(String name) {
        return children.containsKey(name);
    }

    public synchronized List<FSNode> getChildren() {
        return new ArrayList<>(children.values());
    }

    public synchronized int getChildCount() {
        return children.size();
    }

    @Override
    public boolean isDirectory() {
        return true;
    }

    @Override
    public synchronized long getSize() {
        long total = 0;
        for (FSNode child : children.values()) {
            total += child.getSize();
        }
        return total;
    }

    @Override
    public FSNodeInfo toInfo() {
        return new FSNodeInfo(
                getName(),
                getFullPath(),
                true,
                getSize(),
                getModifiedAt(),
                getCreatedAt(),
                true,
                !isReadOnly(),
                true,
                isHidden()
        );
    }
}
