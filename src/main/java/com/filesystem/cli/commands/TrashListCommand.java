package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.core.FileSystem;
import com.filesystem.core.TrashAware;
import com.filesystem.core.TrashBin;
import com.filesystem.core.TrashEntry;

import java.util.List;

public class TrashListCommand implements Command {
    @Override
    public String getName() {
        return "trashlist";
    }

    @Override
    public List<String> getAliases() {
        return List.of("tl", "trash-ls");
    }

    @Override
    public String getDescription() {
        return "Lists trashed items with their restore ids.";
    }

    @Override
    public String getUsage() {
        return "trashlist";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        FileSystem fs = ctx.getFileSystem();
        if (!(fs instanceof TrashAware)) {
            ctx.getErr().println("Current storage does not support trash: " + fs.getFileSystemType());
            return;
        }

        TrashBin bin = ctx.getTrashBin();
        List<TrashEntry> entries = bin.list();

        if (entries.isEmpty()) {
            ctx.getOut().println("Trash is empty.");
            return;
        }

        ctx.getOut().println("=================================================================");
        ctx.getOut().printf("  %-8s  %-7s  %-19s  %-10s  %s%n",
                "ID", "Storage", "Deleted", "Size", "Original path");
        ctx.getOut().println("-----------------------------------------------------------------");
        for (TrashEntry entry : entries) {
            ctx.getOut().printf("  %-8s  %-7s  %-19s  %-10s  %s%n",
                    entry.getId(),
                    entry.getId().split("#")[0],
                    entry.getFormattedDeletedAt(),
                    entry.isDirectory() ? "<DIR>" : formatBytes(entry.getSize()),
                    entry.getOriginalPath());
        }
        ctx.getOut().println("-----------------------------------------------------------------");
        ctx.getOut().printf("  %d item(s), %s total.%n", entries.size(), formatBytes(bin.totalSize()));
        ctx.getOut().println("Restore with: restore <ID>      Purge one: purge <ID>      Purge all: purge -a");
        ctx.getOut().println("=================================================================");
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        int exp = Math.min((int) (Math.log(bytes) / Math.log(1024)), 6);
        char unit = "KMGTPE".charAt(exp - 1);
        return String.format("%.1f %sB", bytes / Math.pow(1024, exp), unit);
    }
}
