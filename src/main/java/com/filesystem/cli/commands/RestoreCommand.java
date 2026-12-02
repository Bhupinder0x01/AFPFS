package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.db.Database;
import com.filesystem.db.TrackedFileSystem;

public class RestoreCommand implements Command {
    @Override
    public String getName() {
        return "restore";
    }

    @Override
    public String getDescription() {
        return "Restores an older saved version of a file (the current content is saved first).";
    }

    @Override
    public String getUsage() {
        return "restore <file> [version]    (see 'versions <file>'; default is the latest version)";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length < 1 || args.length > 2) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }
        if (!Database.isAvailable()) {
            ctx.getErr().println("Restore needs the database, which is not available (see the warning above).");
            return;
        }

        Integer version = null;
        if (args.length == 2) {
            try {
                version = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                ctx.getErr().println("Version must be a number, got: " + args[1]);
                return;
            }
        }

        TrackedFileSystem fs = TrackedFileSystem.wrap(ctx.getFileSystem());
        int restored = fs.restoreVersion(args[0], version);
        String path = fs.resolvePath(args[0]);
        ctx.getOut().println("Restored version " + restored + " of " + path);
        ctx.setLogDetails("RESTORE", path, "version " + restored);
    }
}
