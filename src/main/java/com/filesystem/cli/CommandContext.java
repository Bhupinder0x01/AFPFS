package com.filesystem.cli;

import com.filesystem.core.FileSystem;
import com.filesystem.core.TrashBin;

import java.io.PrintStream;
import java.util.function.Consumer;

public class CommandContext {
    private FileSystem fileSystem;
    private final Consumer<FileSystem> fileSystemUpdater;
    private final PrintStream out;
    private final PrintStream err;
    private final TrashBin trashBin;
    private final AliasTable aliases;
    private final CommandHistory history;
    private boolean running = true;

    public CommandContext(FileSystem fileSystem, Consumer<FileSystem> fileSystemUpdater, PrintStream out, PrintStream err) {
        this(fileSystem, fileSystemUpdater, out, err, new TrashBin(), new AliasTable(), new CommandHistory());
    }

    public CommandContext(FileSystem fileSystem, Consumer<FileSystem> fileSystemUpdater,
                          PrintStream out, PrintStream err, TrashBin trashBin,
                          AliasTable aliases, CommandHistory history) {
        this.fileSystem = fileSystem;
        this.fileSystemUpdater = fileSystemUpdater;
        this.out = out;
        this.err = err;
        this.trashBin = trashBin != null ? trashBin : new TrashBin();
        this.aliases = aliases != null ? aliases : new AliasTable();
        this.history = history != null ? history : new CommandHistory();
    }

    public FileSystem getFileSystem() {
        return fileSystem;
    }

    /**
     * The trash ledger survives a mode switch, so items trashed in VFS storage are
     * still listed while you are in Local storage and can be restored after switching back.
     */
    public TrashBin getTrashBin() {
        return trashBin;
    }

    public AliasTable getAliases() {
        return aliases;
    }

    public CommandHistory getHistory() {
        return history;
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
}
