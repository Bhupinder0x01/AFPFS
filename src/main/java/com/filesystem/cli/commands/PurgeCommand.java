package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.core.FileSystem;
import com.filesystem.core.TrashAware;

import java.util.ArrayList;
import java.util.List;

public class PurgeCommand implements Command {
    @Override
    public String getName() {
        return "purge";
    }

    @Override
    public List<String> getAliases() {
        return List.of("emptytrash");
    }

    @Override
    public String getDescription() {
        return "Permanently deletes trashed items; they cannot be recovered afterwards.";
    }

    @Override
    public String getUsage() {
        return "purge <ID...> | purge -a";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        FileSystem fs = ctx.getFileSystem();
        if (!(fs instanceof TrashAware trashFs)) {
            ctx.getErr().println("Current storage does not support trash: " + fs.getFileSystemType());
            return;
        }

        boolean purgeAll = false;
        List<String> ids = new ArrayList<>();

        for (String arg : args) {
            if (arg.equals("-a") || arg.equals("--all")) {
                purgeAll = true;
            } else if (arg.startsWith("-")) {
                ctx.getErr().println("Unknown option: " + arg);
                return;
            } else {
                ids.add(arg);
            }
        }

        if (purgeAll && !ids.isEmpty()) {
            ctx.getErr().println("Error: use either specific IDs or -a, not both.");
            return;
        }

        if (purgeAll) {
            int count = ctx.getTrashBin().size();
            if (count == 0) {
                ctx.getOut().println("Trash is already empty.");
                return;
            }
            int purged = trashFs.purgeAll();
            ctx.getOut().println("Purged all " + purged + " trashed item(s). This cannot be undone.");
            return;
        }

        if (ids.isEmpty()) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        int purged = 0;
        for (String id : ids) {
            try {
                trashFs.purgeEntry(id);
                purged++;
                ctx.getOut().println("Purged: " + id);
            } catch (Exception e) {
                ctx.getErr().println("Cannot purge " + id + ": " + e.getMessage());
            }
        }

        if (purged == 0) {
            ctx.getErr().println("Nothing was purged.");
        }
    }
}
