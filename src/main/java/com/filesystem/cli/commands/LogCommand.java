package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.db.Database;
import com.filesystem.db.Format;
import com.filesystem.db.LogDao;
import com.filesystem.db.LogEntry;

import java.util.ArrayList;
import java.util.List;

public class LogCommand implements Command {
    @Override
    public String getName() {
        return "log";
    }

    @Override
    public List<String> getAliases() {
        return List.of("history");
    }

    @Override
    public String getDescription() {
        return "Shows the activity log: commands, changes, imports, exports and errors.";
    }

    @Override
    public String getUsage() {
        return "log [-n <count>] [--errors] [--file <path>] [--imports] [--exports] [--action <name>] [--clear]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) {
        if (!Database.isAvailable()) {
            ctx.getErr().println("The log needs the database, which is not available (see the warning above).");
            return;
        }

        int limit = 20;
        boolean errorsOnly = false;
        boolean clear = false;
        String path = null;
        List<String> actions = new ArrayList<>();

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "-n" -> {
                    if (i + 1 >= args.length || !isPositiveInt(args[i + 1])) {
                        ctx.getErr().println("Usage: " + getUsage());
                        return;
                    }
                    limit = Integer.parseInt(args[++i]);
                }
                case "--errors", "-e" -> errorsOnly = true;
                case "--file", "-f" -> {
                    if (i + 1 >= args.length) {
                        ctx.getErr().println("Usage: " + getUsage());
                        return;
                    }
                    path = ctx.getFileSystem().resolvePath(args[++i]);
                }
                case "--imports" -> actions.add("IMPORT");
                case "--exports" -> actions.add("EXPORT");
                case "--action", "-a" -> {
                    if (i + 1 >= args.length) {
                        ctx.getErr().println("Usage: " + getUsage());
                        return;
                    }
                    actions.add(args[++i].toUpperCase());
                }
                case "--clear" -> clear = true;
                default -> {
                    if (isPositiveInt(arg)) {
                        limit = Integer.parseInt(arg);
                    } else {
                        ctx.getErr().println("Unknown option: " + arg);
                        ctx.getErr().println("Usage: " + getUsage());
                        return;
                    }
                }
            }
        }

        if (clear) {
            int removed = LogDao.clear();
            ctx.getOut().println("Log cleared (" + removed + " entries removed).");
            return;
        }

        List<LogEntry> entries = LogDao.query(limit, errorsOnly, path, actions);
        if (entries.isEmpty()) {
            ctx.getOut().println("(no log entries match)");
            return;
        }

        ctx.getOut().printf("%-5s %-19s %-4s %-5s %-13s %-4s  %s%n",
                "ID", "TIME", "FROM", "MODE", "ACTION", "OK?", "PATH / DETAILS");
        ctx.getOut().println("-".repeat(94));
        for (LogEntry e : entries) {
            StringBuilder detail = new StringBuilder();
            if (e.path() != null) {
                detail.append(e.path());
            }
            if (e.message() != null && !e.message().isBlank()) {
                if (detail.length() > 0) {
                    detail.append("  ");
                }
                detail.append("[").append(e.message()).append("]");
            }
            ctx.getOut().printf("%-5d %-19s %-4s %-5s %-13s %-4s  %s%n",
                    e.id(), Format.time(e.timestamp()), e.source(), e.mode(), e.action(),
                    e.failed() ? "FAIL" : "ok", detail);
        }
        ctx.getOut().println("(" + entries.size() + " entries shown)");
    }

    private static boolean isPositiveInt(String s) {
        try {
            return Integer.parseInt(s) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
