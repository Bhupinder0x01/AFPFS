package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.cli.CommandHistory;

import java.util.List;

public class HistoryCommand implements Command {
    @Override
    public String getName() {
        return "history";
    }

    @Override
    public List<String> getAliases() {
        return List.of("hist");
    }

    @Override
    public String getDescription() {
        return "Shows recent commands; replay one with !<number>, !!, or !<text>.";
    }

    @Override
    public String getUsage() {
        return "history [-n <count>] [-c]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        CommandHistory history = ctx.getHistory();

        int count = 20;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-c", "--clear" -> {
                    int cleared = history.size();
                    history.clear();
                    ctx.getOut().println("Cleared " + cleared + " history entry(ies).");
                    return;
                }
                case "-n", "--count" -> {
                    if (i + 1 >= args.length) {
                        ctx.getErr().println("Error: -n requires a number.");
                        return;
                    }
                    try {
                        count = Integer.parseInt(args[++i]);
                    } catch (NumberFormatException e) {
                        ctx.getErr().println("Invalid count: " + args[i]);
                        return;
                    }
                }
                default -> {
                    try {
                        count = Integer.parseInt(args[i]);
                    } catch (NumberFormatException e) {
                        ctx.getErr().println("Usage: " + getUsage());
                        return;
                    }
                }
            }
        }

        List<CommandHistory.HistoryEntry> entries = history.list(count);
        if (entries.isEmpty()) {
            ctx.getOut().println("No commands in history yet.");
            return;
        }

        for (CommandHistory.HistoryEntry entry : entries) {
            ctx.getOut().printf("  %4d  %s%n", entry.number(), entry.line());
        }
        ctx.getOut().println("Replay with: !!   !<number>   !-<back>   !<starting text>");
    }
}
