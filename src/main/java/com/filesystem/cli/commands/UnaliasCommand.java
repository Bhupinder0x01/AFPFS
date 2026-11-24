package com.filesystem.cli.commands;

import com.filesystem.cli.AliasTable;
import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.util.ArrayList;
import java.util.List;

public class UnaliasCommand implements Command {
    @Override
    public String getName() {
        return "unalias";
    }

    @Override
    public String getDescription() {
        return "Removes a command shortcut defined with alias.";
    }

    @Override
    public String getUsage() {
        return "unalias <name...> | unalias -a";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        AliasTable aliases = ctx.getAliases();

        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        if (args[0].equals("-a") || args[0].equals("--all")) {
            int cleared = aliases.size();
            aliases.clear();
            ctx.getOut().println("Removed " + cleared + " alias(es).");
            return;
        }

        List<String> missing = new ArrayList<>();
        int removed = 0;
        for (String arg : args) {
            if (arg.startsWith("-")) {
                ctx.getErr().println("Unknown option: " + arg);
                return;
            }
            if (aliases.remove(arg)) {
                removed++;
                ctx.getOut().println("Removed alias: " + arg);
            } else {
                missing.add(arg);
            }
        }

        for (String name : missing) {
            ctx.getErr().println("No alias defined for: " + name);
        }
        if (removed == 0 && !missing.isEmpty()) {
            ctx.getErr().println("Nothing was removed.");
        }
    }
}
