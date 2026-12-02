package com.filesystem.cli;

import com.filesystem.core.FileSystem;
import com.filesystem.core.FileSystemException;
import com.filesystem.db.AuditContext;
import com.filesystem.db.Database;
import com.filesystem.db.LogDao;
import com.filesystem.db.SettingsDao;
import com.filesystem.db.TrackedFileSystem;
import com.filesystem.vfs.VirtualFileSystem;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

public class Shell {
    private FileSystem fileSystem;
    private final CommandRegistry registry;
    private final PrintStream out;
    private final PrintStream err;
    private final CapturingPrintStream commandErr;
    private final CommandContext context;

    /** Commands whose first non-option argument is a path worth recording in the log. */
    private static final Set<String> PATH_COMMANDS = Set.of(
            "cd", "ls", "mkdir", "touch", "cat", "write", "rm", "cp", "mv", "tree", "stat", "du",
            "versions", "restore");
    /** Commands that act on the current folder when no path is given. */
    private static final Set<String> CURRENT_DIR_COMMANDS = Set.of("ls", "tree", "du");

    private boolean persistSession;
    private String lastSavedMode;
    private final Map<String, String> lastSavedDirs = new HashMap<>();

    public Shell() {
        this(new VirtualFileSystem(true), System.out, System.err);
    }

    public Shell(FileSystem initialFileSystem, PrintStream out, PrintStream err) {
        this.fileSystem = TrackedFileSystem.wrap(initialFileSystem);
        this.registry = new CommandRegistry();
        this.out = out;
        this.err = err;
        this.commandErr = new CapturingPrintStream(err);
        this.context = new CommandContext(
                this.fileSystem,
                fs -> this.fileSystem = TrackedFileSystem.wrap(fs),
                out,
                commandErr
        );
    }

    public void start(InputStream in) {
        persistSession = true; // remember the mode and current folder only for interactive sessions
        printBanner();
        Scanner scanner = new Scanner(in);

        while (context.isRunning()) {
            printPrompt();
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            executeLine(line);
        }
    }

    public void executeLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return;
        }

        List<String> tokens = parseTokens(line);
        if (tokens.isEmpty()) {
            return;
        }

        String commandName = tokens.get(0);
        String[] args = tokens.subList(1, tokens.size()).toArray(new String[0]);

        Command cmd = registry.get(commandName);
        if (cmd == null) {
            err.println("Unknown command: '" + commandName + "'. Type 'help' to see available commands.");
            record(commandName.toUpperCase(), null, false, "Unknown command");
            return;
        }

        // work out what to log before the command runs (a relative path means "relative to where I was")
        String mode = TrackedFileSystem.modeOf(fileSystem);
        String loggedPath = pathForLog(cmd, args);
        String loggedMessage = messageForLog(cmd, args);

        context.clearLogDetails();
        commandErr.reset();
        boolean ok = true;
        String failure = null;

        try (AuditContext.Scope ignored = AuditContext.cli()) {
            cmd.execute(args, context);
        } catch (FileSystemException e) {
            err.println("Error: " + e.getMessage());
            ok = false;
            failure = e.getMessage();
        } catch (Exception e) {
            err.println("Execution failure: " + e.getMessage());
            ok = false;
            failure = e.getMessage();
        }

        // some commands report a problem by printing it instead of throwing
        if (ok && commandErr.firstLine() != null) {
            ok = false;
            failure = commandErr.firstLine();
        }

        if (!cmd.getName().equals("log")) { // looking at the log must not add to it
            String action = context.getLogAction() != null ? context.getLogAction() : cmd.getName().toUpperCase();
            String path = context.getLogAction() != null ? context.getLogPath() : loggedPath;
            String message = ok
                    ? (context.getLogAction() != null ? context.getLogMessage() : loggedMessage)
                    : failure;
            record(action, path, ok, message, mode);
        }

        if (persistSession) {
            saveSessionState();
        }
    }

    private void record(String action, String path, boolean ok, String message) {
        record(action, path, ok, message, TrackedFileSystem.modeOf(fileSystem));
    }

    private void record(String action, String path, boolean ok, String message, String mode) {
        if (Database.isAvailable()) {
            LogDao.add(mode, "CLI", action, path, ok, message);
        }
    }

    private String pathForLog(Command cmd, String[] args) {
        if (!PATH_COMMANDS.contains(cmd.getName())) {
            return null;
        }
        for (String arg : args) {
            if (!arg.startsWith("-")) {
                return fileSystem.resolvePath(arg);
            }
        }
        return CURRENT_DIR_COMMANDS.contains(cmd.getName()) ? fileSystem.getCurrentDirectory() : null;
    }

    /** For cp and mv: record where the item went. */
    private String messageForLog(Command cmd, String[] args) {
        if (!cmd.getName().equals("cp") && !cmd.getName().equals("mv")) {
            return null;
        }
        List<String> paths = new ArrayList<>();
        for (String arg : args) {
            if (!arg.startsWith("-")) {
                paths.add(arg);
            }
        }
        return paths.size() >= 2 ? "-> " + fileSystem.resolvePath(paths.get(1)) : null;
    }

    /** Remembers the storage mode and current folder so the next start can pick up where this one ended. */
    private void saveSessionState() {
        if (!Database.isAvailable()) {
            return;
        }
        String mode = TrackedFileSystem.modeOf(fileSystem);
        if (!mode.equals(lastSavedMode)) {
            SettingsDao.set(SettingsDao.MODE, mode);
            lastSavedMode = mode;
        }
        String dir = fileSystem.getCurrentDirectory();
        if (!dir.equals(lastSavedDirs.get(mode))) {
            SettingsDao.set(SettingsDao.LAST_DIR_PREFIX + mode, dir);
            lastSavedDirs.put(mode, dir);
        }
    }

    private void printPrompt() {
        String modeTag = TrackedFileSystem.unwrap(fileSystem) instanceof VirtualFileSystem ? "VFS" : "LOCAL";
        out.printf("[AFPFS:%s] %s> ", modeTag, fileSystem.getCurrentDirectory());
        out.flush();
    }

    private void printBanner() {
        out.println("==================================================================");
        out.println("      AFPFS - ADVANCED FILE PROCESSING FILE SYSTEM SHELL          ");
        out.println("==================================================================");
        out.println(" Active Storage: " + fileSystem.getFileSystemType());
        out.println(" Type 'help' for available commands, or 'mode' to switch systems.");
        out.println(" Type 'exit' to quit.");
        out.println("==================================================================");
    }

    public static List<String> parseTokens(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean escapeNext = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (escapeNext) {
                current.append(c);
                escapeNext = false;
                continue;
            }

            if (c == '\\') {
                escapeNext = true;
                continue;
            }

            if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                continue;
            }

            if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                continue;
            }

            if (Character.isWhitespace(c) && !inSingleQuotes && !inDoubleQuotes) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }

        if (current.length() > 0) {
            tokens.add(current.toString());
        }

        return tokens;
    }

    public FileSystem getFileSystem() {
        return fileSystem;
    }

    public CommandRegistry getRegistry() {
        return registry;
    }
}
