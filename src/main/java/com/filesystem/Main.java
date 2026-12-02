package com.filesystem;

import com.filesystem.cli.Shell;
import com.filesystem.core.FileSystem;
import com.filesystem.db.SettingsDao;
import com.filesystem.db.TrackedFileSystem;
import com.filesystem.local.LocalFileSystem;
import com.filesystem.vfs.VirtualFileSystem;

public class Main {
    public static void main(String[] args) {
        boolean vfsMode = true;
        boolean modeChosenOnCommandLine = false;
        String singleCommand = null;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--vfs" -> {
                    vfsMode = true;
                    modeChosenOnCommandLine = true;
                }
                case "--local" -> {
                    vfsMode = false;
                    modeChosenOnCommandLine = true;
                }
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

        // Interactive sessions pick up where the last one ended. A flag on the command line always wins,
        // and a one-off --exec command is never affected by saved state.
        boolean interactive = singleCommand == null;
        if (interactive && !modeChosenOnCommandLine) {
            vfsMode = !"local".equals(SettingsDao.get(SettingsDao.MODE));
        }

        FileSystem fs = TrackedFileSystem.wrap(vfsMode ? new VirtualFileSystem(true) : new LocalFileSystem());
        if (interactive) {
            restoreLastDirectory(fs);
        }

        Shell shell = new Shell(fs, System.out, System.err);
        if (singleCommand != null) {
            shell.executeLine(singleCommand);
            return;
        }
        shell.start(System.in);
    }

    private static void restoreLastDirectory(FileSystem fs) {
        String saved = SettingsDao.get(SettingsDao.LAST_DIR_PREFIX + TrackedFileSystem.modeOf(fs));
        if (saved != null) {
            try {
                fs.changeDirectory(saved);
            } catch (Exception ignored) {
                // the folder no longer exists; stay in the default one
            }
        }
    }

    private static void printUsage() {
        System.out.println("AFPFS - Advanced File Processing File System (CLI)");
        System.out.println("Usage: java com.filesystem.Main [options]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  --vfs               Start in Virtual File System mode (default)");
        System.out.println("  --local             Start in Local Host OS File System mode");
        System.out.println("  --exec, -e <cmd>    Execute a single command and exit");
        System.out.println("  --help, -h          Show this help message");
    }
}
