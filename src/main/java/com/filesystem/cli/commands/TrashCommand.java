package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.core.FileSystem;
import com.filesystem.core.FileSystemException;
import com.filesystem.core.TrashAware;
import com.filesystem.core.TrashEntry;

import java.util.ArrayList;
import java.util.List;

public class TrashCommand implements Command {
    @Override
    public String getName() {
        return "trash";
    }

    @Override
    public List<String> getAliases() {
        return List.of("recycle", "bin");
    }

    @Override
    public String getDescription() {
        return "Moves items to the trash instead of deleting them; recover with restore.";
    }

    @Override
    public String getUsage() {
        return "trash <path...>";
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

        List<String> paths = new ArrayList<>();
        for (String arg : args) {
            if (arg.startsWith("-")) {
                ctx.getErr().println("Unknown option: " + arg);
                return;
            }
            paths.add(arg);
        }

        for (String path : paths) {
            TrashEntry entry = trashFs.moveToTrash(path);
            ctx.getOut().printf("Trashed: %s%n", entry.getOriginalPath());
            ctx.getOut().printf("    id: %s    type: %s%n",
                    entry.getId(),
                    entry.isDirectory() ? "directory" : formatBytes(entry.getSize()));
        }

        ctx.getOut().println("Trash now holds " + trashFs.listTrash().size()
                + " item(s). Restore with: restore <id>");
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        exp = Math.min(exp, 6);
        char unit = "KMGTPE".charAt(exp - 1);
        return String.format("%.1f %sB", bytes / Math.pow(1024, exp), unit);
    }
}
