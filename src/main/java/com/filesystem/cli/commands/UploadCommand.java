package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class UploadCommand implements Command {
    @Override
    public String getName() {
        return "upload";
    }

    @Override
    public List<String> getAliases() {
        return List.of("import");
    }

    @Override
    public String getDescription() {
        return "Uploads/imports a file from your computer disk into the current directory.";
    }

    @Override
    public String getUsage() {
        return "upload <host_source_path> [destination_path]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        Path hostSource = Paths.get(args[0]);
        if (!Files.exists(hostSource)) {
            ctx.getErr().println("File not found on host machine: " + args[0]);
            return;
        }

        if (Files.isDirectory(hostSource)) {
            ctx.getErr().println("Cannot upload directories directly. Please specify a file: " + args[0]);
            return;
        }

        String fileName = hostSource.getFileName().toString();
        String destPath;
        if (args.length > 1) {
            destPath = args[1];
            if (ctx.getFileSystem().isDirectory(destPath)) {
                destPath = destPath.endsWith("/") ? destPath + fileName : destPath + "/" + fileName;
            }
        } else {
            String cur = ctx.getFileSystem().getCurrentDirectory();
            destPath = cur.endsWith("/") ? cur + fileName : cur + "/" + fileName;
        }

        byte[] data = Files.readAllBytes(hostSource);
        ctx.getFileSystem().writeBytes(destPath, data);
        ctx.getOut().printf("Uploaded '%s' (%d bytes) -> %s\n", hostSource.getFileName(), data.length, destPath);
        ctx.setLogDetails("IMPORT", ctx.getFileSystem().resolvePath(destPath),
                "from " + hostSource.toAbsolutePath() + " (" + data.length + " bytes)");
    }
}
