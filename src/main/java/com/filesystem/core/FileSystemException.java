package com.filesystem.core;

public class FileSystemException extends Exception {
    private static final long serialVersionUID = 1L;

    public FileSystemException(String message) {
        super(message);
    }

    public FileSystemException(String message, Throwable cause) {
        super(message, cause);
    }
}
