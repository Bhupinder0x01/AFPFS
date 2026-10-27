package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

public class DuCommand implements Command {
    @Override
    public String getName() {
        return "du";
    }

    @Override
    public String getDescription() {
        return "Estimates file or directory space usage.";
    }

    @Override
    public String getUsage() {
        return "du [path]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        String path = args.length > 0 ? args[0] : ".";
        long bytes = ctx.getFileSystem().getDiskUsage(path);

        String formatted;
        if (bytes < 1024) {
            formatted = bytes + " B";
        } else {
            int exp = (int) (Math.log(bytes) / Math.log(1024));
            char unit = "KMGTPE".charAt(exp - 1);
            formatted = String.format("%.2f %sB", bytes / Math.pow(1024, exp), unit);
        }

        ctx.getOut().printf("%-10s  %s (%d bytes)\n", formatted, path, bytes);
    }
}
