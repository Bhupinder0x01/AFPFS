package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.util.ArrayList;
import java.util.List;

public class CpCommand implements Command {
    @Override
    public String getName() {
        return "cp";
    }

    @Override
    public List<String> getAliases() {
        return List.of("copy");
    }

    @Override
    public String getDescription() {
        return "Copies files or directories.";
    }

    @Override
    public String getUsage() {
        return "cp [-r] <source> <destination>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        boolean recursive = false;
        List<String> paths = new ArrayList<>();

        for (String arg : args) {
            if (arg.equals("-r") || arg.equals("-R")) {
                recursive = true;
            } else {
                paths.add(arg);
            }
        }

        if (paths.size() < 2) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String source = paths.get(0);
        String destination = paths.get(1);

        ctx.getFileSystem().copy(source, destination, recursive);
        ctx.getOut().println("Copied " + source + " -> " + destination);
    }
}
