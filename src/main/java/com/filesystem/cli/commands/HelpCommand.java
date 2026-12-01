package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.cli.CommandRegistry;

import java.util.List;

public class HelpCommand implements Command {
    private final CommandRegistry registry;

    public HelpCommand(CommandRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String getName() {
        return "help";
    }

    @Override
    public List<String> getAliases() {
        return List.of("?");
    }

    @Override
    public String getDescription() {
        return "Displays help and list of available commands.";
    }

    @Override
    public String getUsage() {
        return "help [command]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) {
        if (args.length > 0) {
            Command cmd = registry.get(args[0]);
            if (cmd != null) {
                ctx.getOut().println("Command: " + cmd.getName());
                if (!cmd.getAliases().isEmpty()) {
                    ctx.getOut().println("Aliases: " + String.join(", ", cmd.getAliases()));
                }
                ctx.getOut().println("Usage:   " + cmd.getUsage());
                ctx.getOut().println("Details: " + cmd.getDescription());
                return;
            } else {
                ctx.getErr().println("Unknown command: " + args[0]);
                return;
            }
        }

        ctx.getOut().println("==========================================================");
        ctx.getOut().println("       AFPFS (Advanced File Processing File System)       ");
        ctx.getOut().println("==========================================================");
        for (Command cmd : registry.getAllCommands()) {
            ctx.getOut().printf("  %-16s %s\n", cmd.getName(), cmd.getDescription());
        }
        ctx.getOut().println("----------------------------------------------------------");
        ctx.getOut().println("Type 'help <command>' for specific usage details.");
        ctx.getOut().println("==========================================================");
    }
}
