package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.util.List;

public class ClearCommand implements Command {
    @Override
    public String getName() {
        return "clear";
    }

    @Override
    public List<String> getAliases() {
        return List.of("cls");
    }

    @Override
    public String getDescription() {
        return "Clears the console screen.";
    }

    @Override
    public String getUsage() {
        return "clear";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) {
        ctx.getOut().print("\033[H\033[2J");
        ctx.getOut().flush();
    }
}
