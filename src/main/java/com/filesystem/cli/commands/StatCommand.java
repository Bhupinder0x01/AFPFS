package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.core.FSNodeInfo;

import java.util.List;

public class StatCommand implements Command {
    @Override
    public String getName() {
        return "stat";
    }

    @Override
    public List<String> getAliases() {
        return List.of("info");
    }

    @Override
    public String getDescription() {
        return "Displays detailed status and metadata of a file or directory.";
    }

    @Override
    public String getUsage() {
        return "stat <path>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String path = args[0];
        FSNodeInfo info = ctx.getFileSystem().getInfo(path);

        ctx.getOut().println("--------------------------------------------------");
        ctx.getOut().println("  File:         " + info.getName());
        ctx.getOut().println("  Path:         " + info.getPath());
        ctx.getOut().println("  Type:         " + (info.isDirectory() ? "Directory" : "Regular File"));
        ctx.getOut().println("  Size:         " + info.getSize() + " bytes (" + info.getFormattedSize() + ")");
        ctx.getOut().println("  Permissions:  " + info.getPermissionsString());
        ctx.getOut().println("  Readable:     " + (info.isReadable() ? "yes" : "no"));
        ctx.getOut().println("  Writable:     " + (info.isWritable() ? "yes" : "no"));
        ctx.getOut().println("  Executable:   " + (info.isExecutable() ? "yes" : "no"));
        ctx.getOut().println("  Hidden:       " + (info.isHidden() ? "yes" : "no"));
        ctx.getOut().println("  Created:      " + info.getFormattedModifiedTime());
        ctx.getOut().println("  Modified:     " + info.getFormattedModifiedTime());
        ctx.getOut().println("--------------------------------------------------");
    }
}
