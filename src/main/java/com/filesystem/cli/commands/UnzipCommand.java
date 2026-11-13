package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.cli.ZipArchive;

import java.util.List;

public class UnzipCommand implements Command {
    @Override
    public String getName() {
        return "unzip";
    }

    @Override
    public String getDescription() {
        return "Extracts a .zip archive, or lists its contents with -l.";
    }

    @Override
    public String getUsage() {
        return "unzip <archive.zip> [-l] [-d <destination>] [-f]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String archivePath = null;
        String destination = null;
        boolean listOnly = false;
        boolean force = false;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "-l", "--list" -> listOnly = true;
                case "-f", "--force" -> force = true;
                case "-d", "--dir" -> {
                    if (i + 1 >= args.length) {
                        ctx.getErr().println("Error: -d requires a destination path.");
                        return;
                    }
                    destination = args[++i];
                }
                default -> {
                    if (arg.startsWith("-")) {
                        ctx.getErr().println("Unknown option: " + arg);
                        return;
                    }
                    if (archivePath == null) {
                        archivePath = arg;
                    } else if (destination == null) {
                        // Bare second positional is also accepted as the destination.
                        destination = arg;
                    } else {
                        ctx.getErr().println("Unexpected argument: " + arg);
                        return;
                    }
                }
            }
        }

        if (archivePath == null) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        if (listOnly) {
            listArchive(ctx, archivePath);
            return;
        }

        String targetDir = destination != null ? destination : ".";
        int extracted = ZipArchive.extract(ctx.getFileSystem(), archivePath, targetDir, force);
        ctx.getOut().printf("Extracted %d entry(s) to %s%n",
                extracted, ctx.getFileSystem().resolvePath(targetDir));
    }

    private void listArchive(CommandContext ctx, String archivePath) throws Exception {
        List<ZipArchive.EntryInfo> entries = ZipArchive.list(ctx.getFileSystem(), archivePath);

        ctx.getOut().printf("  %-10s  %-9s  %s%n", "Size", "Type", "Entry");
        ctx.getOut().println("------------------------------------------------------------");
        long total = 0;
        for (ZipArchive.EntryInfo entry : entries) {
            total += entry.size();
            ctx.getOut().printf("  %-10s  %-9s  %s%n",
                    entry.directory() ? "<DIR>" : formatBytes(entry.size()),
                    entry.directory() ? "directory" : "file",
                    entry.name());
        }
        ctx.getOut().println("------------------------------------------------------------");
        ctx.getOut().printf("  %d entry(s), %s uncompressed.%n", entries.size(), formatBytes(total));
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        int exp = Math.min((int) (Math.log(bytes) / Math.log(1024)), 6);
        char unit = "KMGTPE".charAt(exp - 1);
        return String.format("%.1f %sB", bytes / Math.pow(1024, exp), unit);
    }
}
