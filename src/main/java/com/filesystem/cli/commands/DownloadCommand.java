package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;

public class DownloadCommand implements Command {
    @Override
    public String getName() {
        return "download";
    }

    @Override
    public List<String> getAliases() {
        return List.of("export");
    }

    @Override
    public String getDescription() {
        return "Downloads/exports a file from the file system to your computer disk.";
    }

    @Override
    public String getUsage() {
        return "download <fs_source_path> <host_dest_path>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length < 2) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        String sourcePath = args[0];
        Path hostDest = Paths.get(args[1]);

        if (ctx.getFileSystem().isDirectory(sourcePath)) {
            ctx.getErr().println("Cannot download a directory directly. Please select a file: " + sourcePath);
            return;
        }

        if (Files.isDirectory(hostDest)) {
            String fileName = Paths.get(sourcePath).getFileName().toString();
            hostDest = hostDest.resolve(fileName);
        }

        byte[] data = ctx.getFileSystem().readBytes(sourcePath);
        if (hostDest.getParent() != null && !Files.exists(hostDest.getParent())) {
            Files.createDirectories(hostDest.getParent());
        }
        Files.write(hostDest, data, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        ctx.getOut().printf("Downloaded %s (%d bytes) -> %s\n", sourcePath, data.length, hostDest.toAbsolutePath());
        ctx.setLogDetails("EXPORT", ctx.getFileSystem().resolvePath(sourcePath),
                "to " + hostDest.toAbsolutePath() + " (" + data.length + " bytes)");
    }
}
