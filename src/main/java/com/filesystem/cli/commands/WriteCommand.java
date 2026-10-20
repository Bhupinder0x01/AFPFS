package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.util.List;

public class WriteCommand implements Command {
    @Override
    public String getName() {
        return "write";
    }

    @Override
    public List<String> getAliases() {
        return List.of("echo");
    }

    @Override
    public String getDescription() {
        return "Writes or appends text to a file.";
    }

    @Override
    public String getUsage() {
        return "write [-a] <file> <text...>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length < 2) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        boolean append = false;
        int startIndex = 0;

        if (args[0].equals("-a") || args[0].equals("--append")) {
            append = true;
            startIndex = 1;
        }

        if (startIndex >= args.length - 1) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String targetFile = args[startIndex];
        StringBuilder sb = new StringBuilder();
        for (int i = startIndex + 1; i < args.length; i++) {
            if (i > startIndex + 1) {
                sb.append(" ");
            }
            sb.append(args[i]);
        }
        sb.append("\n");

        ctx.getFileSystem().writeFile(targetFile, sb.toString(), append);
        ctx.getOut().println((append ? "Appended to " : "Wrote to ") + targetFile);
    }
}
