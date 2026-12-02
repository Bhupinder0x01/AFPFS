package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.db.Database;
import com.filesystem.db.Format;
import com.filesystem.db.TrackedFileSystem;
import com.filesystem.db.VersionDao;
import com.filesystem.db.VersionInfo;

import java.util.List;

public class VersionsCommand implements Command {
    @Override
    public String getName() {
        return "versions";
    }

    @Override
    public String getDescription() {
        return "Lists the saved older versions of a file (latest " + VersionDao.MAX_VERSIONS_PER_FILE + " are kept).";
    }

    @Override
    public String getUsage() {
        return "versions <file>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) {
        if (args.length != 1) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }
        if (!Database.isAvailable()) {
            ctx.getErr().println("Versions need the database, which is not available (see the warning above).");
            return;
        }

        TrackedFileSystem fs = TrackedFileSystem.wrap(ctx.getFileSystem());
        List<VersionInfo> versions = fs.listVersions(args[0]);
        String path = fs.resolvePath(args[0]);
        if (versions.isEmpty()) {
            ctx.getOut().println("No saved versions for " + path
                    + " (a version is saved each time the file is overwritten).");
            return;
        }

        ctx.getOut().println("Saved versions of " + path + " (newest first):");
        ctx.getOut().printf("  %-8s %-19s %10s%n", "VERSION", "SAVED AT", "SIZE");
        for (VersionInfo v : versions) {
            ctx.getOut().printf("  %-8d %-19s %10s%n", v.versionNo(), Format.time(v.savedAt()), Format.size(v.size()));
        }
        ctx.getOut().println("Use: restore " + args[0] + " <version>");
    }
}
