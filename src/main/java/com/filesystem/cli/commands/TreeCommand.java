package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

public class TreeCommand implements Command {
    @Override
    public String getName() {
        return "tree";
    }

    @Override
    public String getDescription() {
        return "Displays a graphical tree structure of directories and files.";
    }

    @Override
    public String getUsage() {
        return "tree [-d <maxDepth>] [path]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        int maxDepth = 0;
        String path = null;

        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-d") && i + 1 < args.length) {
                try {
                    maxDepth = Integer.parseInt(args[++i]);
                } catch (NumberFormatException e) {
                    ctx.getErr().println("Invalid depth: " + args[i]);
                    return;
                }
            } else if (path == null) {
                path = args[i];
            }
        }

        String treeOutput = ctx.getFileSystem().getTree(path, maxDepth);
        ctx.getOut().print(treeOutput);
    }
}
