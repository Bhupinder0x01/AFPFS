package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

public class CatCommand implements Command {
    @Override
    public String getName() {
        return "cat";
    }

    @Override
    public String getDescription() {
        return "Outputs the contents of a file.";
    }

    @Override
    public String getUsage() {
        return "cat <file>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        for (String file : args) {
            String content = ctx.getFileSystem().readFile(file);
            ctx.getOut().print(content);
            if (!content.endsWith("\n")) {
                ctx.getOut().println();
            }
        }
    }
}
