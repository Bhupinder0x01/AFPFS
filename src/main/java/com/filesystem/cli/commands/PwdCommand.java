package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

public class PwdCommand implements Command {
    @Override
    public String getName() {
        return "pwd";
    }

    @Override
    public String getDescription() {
        return "Prints current working directory.";
    }

    @Override
    public String getUsage() {
        return "pwd";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) {
        ctx.getOut().println(ctx.getFileSystem().getCurrentDirectory());
    }
}
