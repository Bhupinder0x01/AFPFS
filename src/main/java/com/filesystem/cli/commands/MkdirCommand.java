package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

public class MkdirCommand implements Command {
    @Override
    public String getName() {
        return "mkdir";
    }

    @Override
    public String getDescription() {
        return "Creates a directory.";
    }

    @Override
    public String getUsage() {
        return "mkdir [-p] <directory>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        boolean createParents = false;
        String path = null;

        for (String arg : args) {
            if (arg.equals("-p")) {
                createParents = true;
            } else if (path == null) {
                path = arg;
            }
        }

        if (path == null) {
            ctx.getErr().println("Error: Directory path required.");
            return;
        }

        ctx.getFileSystem().makeDirectory(path, createParents);
        ctx.getOut().println("Created directory: " + path);
    }
}
