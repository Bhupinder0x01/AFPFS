package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.core.FileSystem;
import com.filesystem.core.TrashAware;
import com.filesystem.core.TrashBin;
import com.filesystem.core.TrashEntry;

import java.util.ArrayList;
import java.util.List;

public class RestoreCommand implements Command {
    @Override
    public String getName() {
        return "restore";
    }

    @Override
    public List<String> getAliases() {
        return List.of("untrash", "unrm");
    }

    @Override
    public String getDescription() {
        return "Restores a trashed item to its original location.";
    }

    @Override
    public String getUsage() {
        return "restore <ID...> [--to <directory>] [--as <new name>]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        FileSystem fs = ctx.getFileSystem();
        if (!(fs instanceof TrashAware trashFs)) {
            ctx.getErr().println("Current storage does not support trash: " + fs.getFileSystemType());
            return;
        }

        List<String> ids = new ArrayList<>();
        String targetDir = null;
        String renameTo = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--to" -> {
                    if (i + 1 >= args.length) {
                        ctx.getErr().println("Error: --to requires a path.");
                        return;
                    }
                    targetDir = args[++i];
                }
                case "--as" -> {
                    if (i + 1 >= args.length) {
                        ctx.getErr().println("Error: --as requires a name.");
                        return;
                    }
                    renameTo = args[++i];
                }
                default -> {
                    if (args[i].startsWith("-")) {
                        ctx.getErr().println("Unknown option: " + args[i]);
                        return;
                    }
                    ids.add(args[i]);
                }
            }
        }

        if (ids.isEmpty()) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        // --as only makes sense for a single item; applying one name to many would
        // silently restore everything under the same name.
        if (renameTo != null && ids.size() > 1) {
            ctx.getErr().println("Error: --as can only be used with a single ID.");
            return;
        }

        int restored = 0;
        for (String id : ids) {
            TrashEntry entry = ctx.getTrashBin().get(id);
            if (entry == null) {
                ctx.getErr().println("No trash entry with id: " + id + ". Run trashlist to see ids.");
                continue;
            }

            String requestedTarget = renameTo != null
                    ? renameWith(entry, renameTo, targetDir)
                    : targetDir;

            try {
                String path = trashFs.restore(id, requestedTarget);
                restored++;
                ctx.getOut().println("Restored " + entry.getOriginalName() + " -> " + path);
            } catch (TrashBin.CollisionException e) {
                String suggestion = e.getSuggestedName();
                ctx.getErr().println("Cannot restore " + id + ": " + e.getMessage());
                if (suggestion != null) {
                    ctx.getErr().println("  Try: restore " + id + " --as " + suggestion);
                }
            }
        }

        if (restored == 0) {
            ctx.getErr().println("Nothing was restored.");
        }
    }

    /**
     * Build a destination path that renames the item while keeping the requested
     * directory, so restore never has to guess where the item belongs.
     */
    private static String renameWith(TrashEntry entry, String newName, String targetDir) {
        if (targetDir != null) {
            String dir = targetDir.endsWith("/") ? targetDir.substring(0, targetDir.length() - 1) : targetDir;
            return dir + "/" + newName;
        }
        String original = entry.getOriginalPath();
        int lastSlash = original.lastIndexOf('/');
        return lastSlash <= 0 ? "/" + newName : original.substring(0, lastSlash) + "/" + newName;
    }
}
