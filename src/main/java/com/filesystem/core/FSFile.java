package com.filesystem.core;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class FSFile extends FSNode {
    private byte[] content;

    public FSFile(String name, FSDirectory parent) {
        super(name, parent);
        this.content = new byte[0];
    }

    public FSFile(String name, FSDirectory parent, byte[] content) {
        super(name, parent);
        this.content = content != null ? Arrays.copyOf(content, content.length) : new byte[0];
    }

    public FSFile(String name, FSDirectory parent, String textContent) {
        super(name, parent);
        this.content = textContent != null ? textContent.getBytes(StandardCharsets.UTF_8) : new byte[0];
    }

    public byte[] getContent() {
        return Arrays.copyOf(content, content.length);
    }

    public void setContent(byte[] newContent) throws FileSystemException {
        if (isReadOnly()) {
            throw new FileSystemException("Cannot write to read-only file: " + getName());
        }
        this.content = newContent != null ? Arrays.copyOf(newContent, newContent.length) : new byte[0];
        setModifiedAt(System.currentTimeMillis());
    }

    public String getTextContent() {
        return new String(content, StandardCharsets.UTF_8);
    }

    public void setTextContent(String text) throws FileSystemException {
        if (text == null) {
            text = "";
        }
        setContent(text.getBytes(StandardCharsets.UTF_8));
    }

    public void appendText(String text) throws FileSystemException {
        if (isReadOnly()) {
            throw new FileSystemException("Cannot append to read-only file: " + getName());
        }
        if (text == null || text.isEmpty()) {
            return;
        }
        byte[] toAppend = text.getBytes(StandardCharsets.UTF_8);
        byte[] combined = new byte[content.length + toAppend.length];
        System.arraycopy(content, 0, combined, 0, content.length);
        System.arraycopy(toAppend, 0, combined, content.length, toAppend.length);
        this.content = combined;
        setModifiedAt(System.currentTimeMillis());
    }

    @Override
    public boolean isDirectory() {
        return false;
    }

    @Override
    public long getSize() {
        return content.length;
    }

    @Override
    public FSNodeInfo toInfo() {
        return new FSNodeInfo(
                getName(),
                getFullPath(),
                false,
                getSize(),
                getModifiedAt(),
                getCreatedAt(),
                true,
                !isReadOnly(),
                false,
                isHidden()
        );
    }
}
