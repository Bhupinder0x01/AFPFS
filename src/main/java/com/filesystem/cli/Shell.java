package com.filesystem.cli;

import com.filesystem.core.FileSystem;
import com.filesystem.core.FileSystemException;
import com.filesystem.core.TrashAware;
import com.filesystem.core.TrashBin;
import com.filesystem.vfs.VirtualFileSystem;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Shell {
    private FileSystem fileSystem;
    private final CommandRegistry registry;
    private final PrintStream out;
    private final PrintStream err;
    private final CommandContext context;

    public Shell() {
        this(new VirtualFileSystem(true), System.out, System.err);
    }

    public Shell(FileSystem initialFileSystem, PrintStream out, PrintStream err) {
        this.fileSystem = initialFileSystem;
        this.registry = new CommandRegistry();
        this.out = out;
        this.err = err;

        // Adopt the backend's own trash ledger so the shell, the mode switch, and the
        // commands all read and write the same one.
        TrashBin trashBin = initialFileSystem instanceof TrashAware aware
                ? aware.getTrashBin()
                : new TrashBin();

        this.context = new CommandContext(
                this.fileSystem,
                fs -> this.fileSystem = fs,
                out,
                err,
                trashBin,
                new AliasTable(),
                new CommandHistory()
        );
    }

    public void start(InputStream in) {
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

        String raw = line.trim();

        String expanded = context.getAliases().expand(raw);
        if (!expanded.equals(raw)) {
            out.println("(alias) " + expanded);
        }

        // History recall: a line whose first token is !! / !<number> / !-<back> / !<text>
        // replays a stored command. Lookups happen before anything is added, and the
        // resolved command is what gets recorded, so chained recalls always resolve.
        String recallToken = firstToken(expanded);
        if (isRecallToken(recallToken)) {
            String recalled = context.getHistory().recall(recallToken);
            if (recalled == null) {
                err.println("No matching command for: " + recallToken);
                return;
            }
            String remainder = expanded.substring(recallToken.length()).trim();
            String replayed = remainder.isEmpty() ? recalled : recalled + " " + remainder;
            out.println("Replayed: " + replayed);
            context.getHistory().add(replayed);
            dispatch(replayed);
            return;
        }

        context.getHistory().add(raw);
        dispatch(expanded);
    }

    private void dispatch(String line) {
        List<String> tokens = parseTokens(line);
        if (tokens.isEmpty()) {
            return;
        }

        String commandName = tokens.get(0);
        String[] args = tokens.subList(1, tokens.size()).toArray(new String[0]);

        Command cmd = registry.get(commandName);
        if (cmd == null) {
            err.println("Unknown command: '" + commandName + "'. Type 'help' to see available commands.");
            return;
        }

        try {
            cmd.execute(args, context);
        } catch (FileSystemException e) {
            err.println("Error: " + e.getMessage());
        } catch (Exception e) {
            err.println("Execution failure: " + e.getMessage());
        }
    }

    private static String firstToken(String line) {
        int i = 0;
        while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
            i++;
        }
        int start = i;
        while (i < line.length() && !Character.isWhitespace(line.charAt(i))) {
            i++;
        }
        return i > start ? line.substring(start, i) : null;
    }

    /**
     * `!!`, `!<number>`, `!-<back>` and `!<text>` are recalls. A bare `!` is not, so a
     * quoted argument like `grep "!TODO" notes.txt` is unaffected: it is never the
     * first token of a line.
     */
    private static boolean isRecallToken(String token) {
        if (token == null || token.length() < 2 || token.charAt(0) != '!') {
            return false;
        }
        String rest = token.substring(1);
        if (rest.equals("!")) {
            return true;
        }
        char c = rest.charAt(0);
        return Character.isDigit(c) || c == '-' || Character.isLetter(c);
    }

    private void printPrompt() {
        String modeTag = fileSystem instanceof VirtualFileSystem ? "VFS" : "LOCAL";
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

            // Inside single quotes everything is literal, backslashes included. That is
            // what makes `grep -E '\s+class'` reach the command intact; before this, the
            // escape was consumed here and the pattern arrived as `s+class`.
            if (c == '\\') {
                if (inSingleQuotes) {
                    current.append(c);
                } else {
                    escapeNext = true;
                }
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
