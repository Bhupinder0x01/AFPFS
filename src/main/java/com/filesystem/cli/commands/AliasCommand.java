package com.filesystem.cli.commands;

import com.filesystem.cli.AliasTable;
import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.util.List;
import java.util.Map;

public class AliasCommand implements Command {
    @Override
    public String getName() {
        return "alias";
    }

    @Override
    public String getDescription() {
        return "Defines or lists command shortcuts, e.g. alias ll = ls -l.";
    }

    @Override
    public String getUsage() {
        return "alias [<name> = <expansion>] [-c]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        AliasTable aliases = ctx.getAliases();

        if (args.length == 0) {
            listAliases(ctx, aliases);
            return;
        }

        if (args[0].equals("-c") || args[0].equals("--clear")) {
            int cleared = aliases.size();
            aliases.clear();
            ctx.getOut().println("Removed " + cleared + " alias(es).");
            return;
        }

        // Accept `alias ll ls -l` as well as `alias ll = ls -l`.
        String name;
        StringBuilder expansion = new StringBuilder();

        int i = 0;
        name = args[0];
        i = 1;
        if (i < args.length && args[i].equals("=")) {
            i++;
        }
        for (; i < args.length; i++) {
            if (expansion.length() > 0) {
                expansion.append(' ');
            }
            expansion.append(args[i]);
        }

        if (expansion.isEmpty()) {
            String existing = aliases.get(name);
            if (existing == null) {
                ctx.getErr().println("No alias defined for: " + name);
                ctx.getErr().println("Usage: " + getUsage());
            } else {
                ctx.getOut().printf("  %-12s = %s%n", name, existing);
            }
            return;
        }

        try {
            aliases.set(name, expansion.toString());
            ctx.getOut().printf("Alias set: %s = %s%n", name, expansion);
        } catch (IllegalArgumentException e) {
            ctx.getErr().println("Cannot define alias: " + e.getMessage());
        }
    }

    private void listAliases(CommandContext ctx, AliasTable aliases) {
        if (aliases.isEmpty()) {
            ctx.getOut().println("No aliases defined. Try: alias ll = ls -l");
            return;
        }
        ctx.getOut().println("Defined aliases:");
        for (Map.Entry<String, String> entry : aliases.list()) {
            ctx.getOut().printf("  %-12s = %s%n", entry.getKey(), entry.getValue());
        }
        ctx.getOut().println("Remove one with: unalias <name>");
    }
}
