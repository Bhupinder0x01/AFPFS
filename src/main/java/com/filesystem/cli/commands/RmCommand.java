package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.util.List;

public class RmCommand implements Command {
    @Override
    public String getName() {
        return "rm";
    }

    @Override
    public List<String> getAliases() {
        return List.of("del", "delete");
    }

    @Override
    public String getDescription() {
        return "Removes files or directories.";
    }

    @Override
    public String getUsage() {
        return "rm [-r] <path...>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        boolean recursive = false;
        for (String arg : args) {
            if (arg.equals("-r") || arg.equals("-rf") || arg.equals("-f")) {
                recursive = true;
            }
        }

        for (String arg : args) {
            if (arg.startsWith("-")) {
                continue;
            }
            ctx.getFileSystem().delete(arg, recursive);
            ctx.getOut().println("Removed: " + arg);
        }
    }
}
