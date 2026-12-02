package com.filesystem.cli;

import com.filesystem.core.FileSystem;

import java.io.PrintStream;
import java.util.function.Consumer;

public class CommandContext {
    private FileSystem fileSystem;
    private final Consumer<FileSystem> fileSystemUpdater;
    private final PrintStream out;
    private final PrintStream err;
    private boolean running = true;
    private String logAction;
    private String logPath;
    private String logMessage;

    public CommandContext(FileSystem fileSystem, Consumer<FileSystem> fileSystemUpdater, PrintStream out, PrintStream err) {
        this.fileSystem = fileSystem;
        this.fileSystemUpdater = fileSystemUpdater;
        this.out = out;
        this.err = err;
    }

    public FileSystem getFileSystem() {
        return fileSystem;
    }

    public void setFileSystem(FileSystem fileSystem) {
        this.fileSystem = fileSystem;
        if (fileSystemUpdater != null) {
            fileSystemUpdater.accept(fileSystem);
        }
    }

    public PrintStream getOut() {
        return out;
    }

    public PrintStream getErr() {
        return err;
    }

    public boolean isRunning() {
        return running;
    }

    public void stopRunning() {
        this.running = false;
    }

    /**
     * A command can describe what it did in more detail than its name (e.g. an upload is logged as an
     * IMPORT with the source file). The shell writes this to the log after the command finishes.
     */
    public void setLogDetails(String action, String path, String message) {
        this.logAction = action;
        this.logPath = path;
        this.logMessage = message;
    }

    public String getLogAction() {
        return logAction;
    }

    public String getLogPath() {
        return logPath;
    }

    public String getLogMessage() {
        return logMessage;
    }

    public void clearLogDetails() {
        this.logAction = null;
        this.logPath = null;
        this.logMessage = null;
    }
}
