package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

public class CdCommand implements Command {
    @Override
    public String getName() {
        return "cd";
    }

    @Override
    public String getDescription() {
        return "Changes the current working directory.";
    }

    @Override
    public String getUsage() {
        return "cd <directory>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        String target = args.length > 0 ? args[0] : "~";
        ctx.getFileSystem().changeDirectory(target);
        ctx.getOut().println(ctx.getFileSystem().getCurrentDirectory());
    }
}
