package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.core.FSNodeInfo;

import java.util.List;

public class FindCommand implements Command {
    @Override
    public String getName() {
        return "find";
    }

    @Override
    public List<String> getAliases() {
        return List.of("search");
    }

    @Override
    public String getDescription() {
        return "Searches for files or directories by name.";
    }

    @Override
    public String getUsage() {
        return "find <query> [startPath]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String query = args[0];
        String startPath = args.length > 1 ? args[1] : null;

        if (query.equals("-name") && args.length > 1) {
            query = args[1];
            startPath = args.length > 2 ? args[2] : null;
        }

        List<FSNodeInfo> matches = ctx.getFileSystem().search(query, startPath);
        if (matches.isEmpty()) {
            ctx.getOut().println("No matches found for: " + query);
            return;
        }

        ctx.getOut().println("Found " + matches.size() + " match(es):");
        for (FSNodeInfo info : matches) {
            ctx.getOut().printf("  %-6s  %-10s  %s\n",
                    info.isDirectory() ? "<DIR>" : "<FILE>",
                    info.getFormattedSize(),
                    info.getPath());
        }
    }
}
