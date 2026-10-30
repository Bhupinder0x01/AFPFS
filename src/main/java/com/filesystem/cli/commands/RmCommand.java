package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.core.TrashAware;
import com.filesystem.core.TrashEntry;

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
        return "Removes files or directories, or sends them to the trash with -t.";
    }

    @Override
    public String getUsage() {
        return "rm [-r] [-t] <path...>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        boolean recursive = false;
        boolean toTrash = false;

        for (String arg : args) {
            if (arg.equals("-r") || arg.equals("-rf") || arg.equals("-fr")) {
                recursive = true;
            } else if (arg.equals("-t") || arg.equals("--trash")) {
                toTrash = true;
            }
        }

        for (String arg : args) {
            if (arg.startsWith("-")) {
                continue;
            }
            if (toTrash && ctx.getFileSystem() instanceof TrashAware trashFs) {
                TrashEntry entry = trashFs.moveToTrash(arg);
                ctx.getOut().println("Trashed: " + arg + "  (id " + entry.getId() + ")");
            } else {
                ctx.getFileSystem().delete(arg, recursive);
                ctx.getOut().println("Removed: " + arg);
            }
        }
    }
}
