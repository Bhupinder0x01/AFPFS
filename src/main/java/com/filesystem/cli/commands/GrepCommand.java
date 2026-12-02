package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

public class GrepCommand implements Command {
    @Override
    public String getName() {
        return "grep";
    }

    @Override
    public String getDescription() {
        return "Searches for matching text inside a file.";
    }

    @Override
    public String getUsage() {
        return "grep <pattern> <file>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length < 2) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String pattern = args[0];
        String filePath = args[1];

        String content = ctx.getFileSystem().readFile(filePath);
        String[] lines = content.split("\r?\n");

        int matchCount = 0;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains(pattern)) {
                ctx.getOut().printf("  %4d: %s\n", (i + 1), lines[i]);
                matchCount++;
            }
        }

        if (matchCount == 0) {
            ctx.getOut().println("No matching lines found.");
        }
    }
}
