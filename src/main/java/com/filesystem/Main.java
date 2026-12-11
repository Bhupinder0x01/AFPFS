package com.filesystem;

import com.filesystem.cli.Shell;
import com.filesystem.core.FileSystem;
import com.filesystem.gui.FileManagerGUI;
import com.filesystem.local.LocalFileSystem;
import com.filesystem.vfs.VirtualFileSystem;

import java.awt.GraphicsEnvironment;

public class Main {
    public static void main(String[] args) {
        boolean guiMode = false;
        boolean vfsMode = true;
        String singleCommand = null;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--gui", "-g" -> guiMode = true;
                case "--cli", "-c" -> guiMode = false;
                case "--vfs" -> vfsMode = true;
                case "--local" -> vfsMode = false;
                case "--exec", "-e" -> {
                    if (i + 1 < args.length) {
                        singleCommand = args[++i];
                    }
                }
                case "--help", "-h" -> {
                    printUsage();
                    return;
                }
                default -> {
                    System.err.println("Unrecognized option: " + arg);
                    printUsage();
                    return;
                }
            }
        }

        FileSystem fs = vfsMode ? new VirtualFileSystem(true) : new LocalFileSystem();

        if (singleCommand != null) {
            Shell shell = new Shell(fs, System.out, System.err);
            shell.executeLine(singleCommand);
            return;
        }

        if (guiMode) {
            if (GraphicsEnvironment.isHeadless()) {
                System.err.println("Error: Graphical environment not available in headless mode. Falling back to CLI.");
                launchCli(fs);
            } else {
                System.out.println("Launching AFPFS Graphical User Interface (Swing)...");
                FileManagerGUI.launch(fs);
            }
        } else {
            launchCli(fs);
        }
    }

    private static void launchCli(FileSystem fs) {
        Shell shell = new Shell(fs, System.out, System.err);
        shell.start(System.in);
    }

    private static void printUsage() {
        System.out.println("AFPFS - Advanced File Processing File System");
        System.out.println("Usage: java com.filesystem.Main [options]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  --cli, -c           Run in interactive terminal/shell mode (default)");
        System.out.println("  --gui, -g           Launch Swing GUI File Explorer");
        System.out.println("  --vfs               Start in Virtual File System mode (default)");
        System.out.println("  --local             Start in Local Host OS File System mode");
        System.out.println("  --exec, -e <cmd>    Execute a single command and exit");
        System.out.println("  --help, -h          Show this help message");
    }
}
