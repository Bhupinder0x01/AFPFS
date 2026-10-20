package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

public class TouchCommand implements Command {
    @Override
    public String getName() {
        return "touch";
    }

    @Override
    public String getDescription() {
        return "Creates an empty file or updates timestamp.";
    }

    @Override
    public String getUsage() {
        return "touch <file>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        for (String filePath : args) {
            if (ctx.getFileSystem().exists(filePath)) {
                ctx.getFileSystem().writeFile(filePath, ctx.getFileSystem().readFile(filePath), false);
            } else {
                ctx.getFileSystem().createFile(filePath);
            }
            ctx.getOut().println("Touched: " + filePath);
        }
    }
}
