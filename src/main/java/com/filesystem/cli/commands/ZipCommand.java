package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.cli.ZipArchive;

import java.util.ArrayList;
import java.util.List;

public class ZipCommand implements Command {
    @Override
    public String getName() {
        return "zip";
    }

    @Override
    public String getDescription() {
        return "Creates a .zip archive of a file or directory tree.";
    }

    @Override
    public String getUsage() {
        return "zip <archive.zip> <source path> [-r]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        List<String> positional = new ArrayList<>();
        boolean recursive = false;

        for (String arg : args) {
            if (arg.equals("-r") || arg.equals("-R")) {
                recursive = true;
            } else if (arg.startsWith("-")) {
                ctx.getErr().println("Unknown option: " + arg);
                return;
            } else {
                positional.add(arg);
            }
        }

        if (positional.size() < 2) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String archivePath = positional.get(0);
        String sourcePath = positional.get(1);

        if (!archivePath.toLowerCase().endsWith(".zip")) {
            archivePath = archivePath + ".zip";
            ctx.getOut().println("Note: archive name adjusted to " + archivePath);
        }

        ZipArchive.CreateReport report = ZipArchive.create(
                ctx.getFileSystem(), sourcePath, archivePath, recursive);

        ctx.getOut().printf("Created %s  (%d entry(s), %s)%n",
                ctx.getFileSystem().resolvePath(archivePath),
                report.entries(),
                formatBytes(report.compressedBytes()));

        for (String skipped : report.skipped()) {
            ctx.getErr().println("Skipped: " + skipped);
        }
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
