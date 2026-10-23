package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.util.List;

public class ExitCommand implements Command {
    @Override
    public String getName() {
        return "exit";
    }

    @Override
    public List<String> getAliases() {
        return List.of("quit", "q");
    }

    @Override
    public String getDescription() {
        return "Exits the AFPFS shell.";
    }

    @Override
    public String getUsage() {
        return "exit";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) {
        ctx.getOut().println("Goodbye!");
        ctx.stopRunning();
    }
}
