package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.util.List;

public class MvCommand implements Command {
    @Override
    public String getName() {
        return "mv";
    }

    @Override
    public List<String> getAliases() {
        return List.of("move", "ren", "rename");
    }

    @Override
    public String getDescription() {
        return "Moves or renames files and directories.";
    }

    @Override
    public String getUsage() {
        return "mv <source> <destination>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length < 2) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String source = args[0];
        String destination = args[1];

        ctx.getFileSystem().move(source, destination);
        ctx.getOut().println("Moved " + source + " -> " + destination);
    }
}
