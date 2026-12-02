package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.core.FSNodeInfo;
import com.filesystem.db.SettingsDao;

import java.util.List;

public class LsCommand implements Command {
    @Override
    public String getName() {
        return "ls";
    }

    @Override
    public List<String> getAliases() {
        return List.of("dir", "list");
    }

    @Override
    public String getDescription() {
        return "Lists directory contents with optional details.";
    }

    @Override
    public String getUsage() {
        return "ls [-a] [-l] [path]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        // 'config show_hidden true' makes hidden files show without -a
        boolean showHidden = SettingsDao.getBoolean(SettingsDao.SHOW_HIDDEN, false);
        boolean longFormat = false;
        String path = null;

        for (String arg : args) {
            if (arg.startsWith("-")) {
                if (arg.contains("a")) showHidden = true;
                if (arg.contains("l")) longFormat = true;
            } else if (path == null) {
                path = arg;
            }
        }

        List<FSNodeInfo> items = ctx.getFileSystem().listDirectory(path, showHidden);
        if (items.isEmpty()) {
            ctx.getOut().println("(empty directory)");
            return;
        }

        if (longFormat) {
            ctx.getOut().printf("%-10s  %-10s  %-19s  %s\n", "Permissions", "Size", "Last Modified", "Name");
            ctx.getOut().println("---------------------------------------------------------------");
            for (FSNodeInfo item : items) {
                String suffix = item.isDirectory() ? "/" : "";
                ctx.getOut().printf("%-10s  %10s  %-19s  %s\n",
                        item.getPermissionsString(),
                        item.getFormattedSize(),
                        item.getFormattedModifiedTime(),
                        item.getName() + suffix);
            }
        } else {
            for (FSNodeInfo item : items) {
                String suffix = item.isDirectory() ? "/" : "";
                ctx.getOut().print(item.getName() + suffix + "  ");
            }
            ctx.getOut().println();
        }
    }
}
