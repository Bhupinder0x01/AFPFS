package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.db.TrackedFileSystem;
import com.filesystem.local.LocalFileSystem;
import com.filesystem.vfs.VirtualFileSystem;

public class ModeCommand implements Command {
    @Override
    public String getName() {
        return "mode";
    }

    @Override
    public String getDescription() {
        return "Switches between AFPFS Virtual Storage and AFPFS Local Host Storage.";
    }

    @Override
    public String getUsage() {
        return "mode [vfs|local]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) {
        if (args.length == 0) {
            ctx.getOut().println("Current mode: " + ctx.getFileSystem().getFileSystemType());
            ctx.getOut().println("Usage: mode vfs | mode local");
            return;
        }

        String targetMode = args[0].toLowerCase();
        if (targetMode.equals("vfs") || targetMode.equals("virtual")) {
            ctx.setFileSystem(TrackedFileSystem.wrap(new VirtualFileSystem(true)));
            ctx.getOut().println("Switched to AFPFS Virtual Storage (In-Memory).");
        } else if (targetMode.equals("local") || targetMode.equals("host") || targetMode.equals("os")) {
            ctx.setFileSystem(TrackedFileSystem.wrap(new LocalFileSystem()));
            ctx.getOut().println("Switched to AFPFS Local Storage (Host OS).");
        } else {
            ctx.getErr().println("Unknown mode: " + args[0] + " (valid options: 'vfs', 'local')");
        }
    }
}
