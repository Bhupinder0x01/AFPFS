package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.db.Database;
import com.filesystem.db.Format;
import com.filesystem.db.TrackedFileSystem;
import com.filesystem.db.TrashDao;

import java.util.List;

public class TrashCommand implements Command {
    @Override
    public String getName() {
        return "trash";
    }

    @Override
    public List<String> getAliases() {
        return List.of("bin");
    }

    @Override
    public String getDescription() {
        return "Recycle bin: lists deleted items, restores them, or empties the bin.";
    }

    @Override
    public String getUsage() {
        return "trash [list] | trash restore <id> [new_path] | trash purge <id> | trash empty";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (!Database.isAvailable()) {
            ctx.getErr().println("The trash needs the database, which is not available (see the warning above).");
            return;
        }
        TrackedFileSystem fs = TrackedFileSystem.wrap(ctx.getFileSystem());
        String action = args.length == 0 ? "list" : args[0].toLowerCase();

        switch (action) {
            case "list", "ls" -> list(fs, ctx);
            case "restore" -> {
                if (args.length < 2 || args.length > 3) {
                    ctx.getErr().println("Usage: trash restore <id> [new_path]");
                    return;
                }
                Long id = parseId(args[1], ctx);
                if (id == null) {
                    return;
                }
                String target = fs.restoreFromTrash(id, args.length == 3 ? args[2] : null);
                ctx.getOut().println("Restored to: " + target);
                ctx.setLogDetails("TRASH_RESTORE", target, "item " + id);
            }
            case "purge" -> {
                if (args.length != 2) {
                    ctx.getErr().println("Usage: trash purge <id>");
                    return;
                }
                Long id = parseId(args[1], ctx);
                if (id == null) {
                    return;
                }
                fs.purgeTrashItem(id);
                ctx.getOut().println("Permanently removed item " + id + " from the trash.");
                ctx.setLogDetails("TRASH_PURGE", null, "item " + id);
            }
            case "empty" -> {
                int removed = fs.emptyTrash();
                ctx.getOut().println("Trash emptied (" + removed + " item(s) permanently removed).");
                ctx.setLogDetails("TRASH_EMPTY", null, removed + " item(s)");
            }
            default -> {
                ctx.getErr().println("Unknown trash action: " + args[0]);
                ctx.getErr().println("Usage: " + getUsage());
            }
        }
    }

    private void list(TrackedFileSystem fs, CommandContext ctx) {
        List<TrashDao.Item> items = fs.listTrash();
        if (items.isEmpty()) {
            ctx.getOut().println("(trash is empty)");
            return;
        }
        ctx.getOut().printf("%-5s %-19s %-5s %10s  %s%n", "ID", "DELETED", "TYPE", "SIZE", "ORIGINAL PATH");
        ctx.getOut().println("-".repeat(80));
        for (TrashDao.Item item : items) {
            ctx.getOut().printf("%-5d %-19s %-5s %10s  %s%n",
                    item.id(), Format.time(item.deletedAt()), item.dir() ? "dir" : "file",
                    Format.size(item.size()), item.path());
        }
        ctx.getOut().println("Use: trash restore <id>   |   trash purge <id>   |   trash empty");
    }

    private Long parseId(String text, CommandContext ctx) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            ctx.getErr().println("The id must be a number, got: " + text);
            return null;
        }
    }
}
