# AFPFS – Advanced File Processing File System (CLI + JDBC/MySQL)

AFPFS is a file system manager written in **Java 21**. It is a **terminal-only** application (no GUI)
with a Unix-style command shell, two storage backends (virtual in-memory and the real file system),
and a **MySQL database accessed through JDBC** that keeps an activity log, file versions, a recycle
bin and remembered settings.

<p align="center">
  <img src="https://ik.imagekit.io/nyhyv56axt/AFPFS_%20Advanced%20File%20Processing%20System.png
" alt="AlgoTrade — Algorithmic Crypto Trading Dashboard" width="100%" />
</p>

- Every command, with how it works, and the demo script: **[COMMANDS.md](COMMANDS.md)**
- This file: overview, setup, architecture, configuration.

## Features

- **Virtual Storage (VFS):** an in-memory file system with directories, files, permissions, sizes and
  timestamps. Nothing touches your computer; the files are gone on exit.
- **Local Storage:** manages the real files on your machine through `java.nio.file`.
- **CLI shell:** 26 Unix-style commands (`ls`, `cd`, `mkdir`, `cp`, `mv`, `rm`, `find`, `grep`, `upload`, `download`, …).
- **MySQL via JDBC** (works in both storage modes):
  - **Activity log** – every command, import (upload), export (download) and error.
  - **Versions** – the old content of a file each time it is overwritten (newest 10 per file) and `restore`.
  - **Recycle bin** – deleted files/folders are kept in MySQL until you empty the trash.
  - **Settings** – last mode and folder, show-hidden flag.
- **Cross-platform:** the code is plain Java and runs on macOS, Linux and Windows. Scripts are provided
  for macOS/Linux (`.sh`) and Windows (`.bat`). The project is demonstrated on macOS.

## Requirements

| Needed | Details |
|---|---|
| Java JDK 21+ | macOS: `brew install openjdk@21`. Check with `java -version` and `javac -version`. |
| MySQL Server 8+ | Running locally (the same server you open in MySQL Workbench). |
| MySQL Workbench | Optional, but used to look at the data (`database/demo-queries.sql`). |
| MySQL Connector/J | The JDBC driver jar. `./get-driver.sh` downloads it to `lib/` (internet needed once). |

No Maven or other tools are required (a `pom.xml` is included as an alternative build).

## Quick start (macOS / Linux)

```bash
cd AFPFS-CLI
chmod +x *.sh               # first time only
# 1. start MySQL, 2. put your MySQL password into afpfs-db.properties
./build.sh                  # compile into bin/ and download the MySQL driver into lib/
./run.sh                    # start the shell (virtual file system)
```

Windows: `build.bat` then `run.bat` (download `mysql-connector-j-8.4.0.jar` into `lib\` by hand if it is not there).

Maven alternative: `mvn package`, then `java -jar target/afpfs-1.0.0.jar` (the driver is bundled into that jar;
run it from the folder that contains `afpfs-db.properties`).

### Command-line options

| Option | Description |
|---|---|
| `--vfs` | Virtual file system (default) |
| `--local` | Real file system |
| `--exec`, `-e <cmd>` | Run one command and exit |
| `--help`, `-h` | Show usage |

Without `--vfs`/`--local` an interactive session continues in the mode and folder of the previous session.

## Database setup (MySQL)

1. **Start the server** and make sure you can log in with MySQL Workbench.
2. **Edit `afpfs-db.properties`** (the only place the connection is defined):
   ```properties
   db.url=jdbc:mysql://localhost:3306/afpfs?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
   db.user=root
   db.password=your_mysql_password
   ```
3. **Run AFPFS.** On the first connection it creates the database `afpfs` and these tables:
   `logs`, `versions`, `settings`, `trash`.
   (Prefer to do it by hand? Run `database/schema.sql` in Workbench – the result is identical.)

Settings can also be given as JVM properties, which win over the file:
`-Dafpfs.db.url=… -Dafpfs.db.user=… -Dafpfs.db.password=…`, and `-Dafpfs.db.config=/other/file.properties`
points to a different properties file.

If the database cannot be reached (server stopped, wrong password, driver jar missing) AFPFS prints one
warning with a hint and keeps working; only `log`, `versions`, `restore`, `trash` and `config` are unavailable.

### Tables

| Table | Purpose | Key columns |
|---|---|---|
| `logs` | activity log | `ts`, `mode`, `source`, `action`, `path`, `status` (OK/FAIL), `message` |
| `versions` | old file contents | `mode`, `path`, `version_no`, `content` (LONGBLOB), `size`, `saved_at` |
| `trash` | recycle bin | `batch_id`, `mode`, `original_path`, `is_dir`, `is_root`, `content` (LONGBLOB), `size`, `deleted_at` |
| `settings` | key/value settings | `setting_key` (PK), `setting_value` |

All tables use InnoDB and `utf8mb4`. Path columns use a binary collation so `Notes.txt` and `notes.txt`
stay different files, as they are in AFPFS.

Limits: files over 10 MB are not versioned; items over 50 MB (or more than 5000 entries) are deleted
permanently instead of going to the trash. Because file contents are stored in the database, very large
files also need a large enough `max_allowed_packet` on the MySQL server (the MySQL 8 default of 64 MB is enough).

## Project structure

```
AFPFS-CLI/
├── src/main/java/com/filesystem/
│   ├── Main.java            entry point and option parsing
│   ├── core/                FileSystem interface, node models (FSNode, FSFile, FSDirectory, FSNodeInfo), exception
│   ├── vfs/                 VirtualFileSystem  - in-memory implementation
│   ├── local/               LocalFileSystem    - real disk implementation (java.nio.file)
│   ├── db/                  JDBC layer
│   │   ├── DbConfig         where the connection settings come from
│   │   ├── Database         the JDBC connection, schema creation, transactions
│   │   ├── LogDao / VersionDao / TrashDao / SettingsDao   one DAO per table
│   │   ├── TrackedFileSystem   decorator that adds versions, trash and logging to any FileSystem
│   │   └── AuditContext, Format, LogEntry, VersionInfo    helpers and records
│   └── cli/                 Shell, CommandRegistry, Command, CommandContext, commands/ (one class per command)
├── database/
│   ├── schema.sql           the 4 tables, for creating them by hand in Workbench (optional)
│   └── demo-queries.sql     queries to show the stored data during a presentation
├── afpfs-db.properties      MySQL connection settings
├── build.sh / run.sh / get-driver.sh     macOS & Linux scripts
├── build.bat / run.bat                    Windows scripts
├── lib/                     MySQL JDBC driver jar (downloaded by get-driver.sh)
├── pom.xml                  optional Maven build
├── COMMANDS.md              all commands, how they work, demo script, JDBC talking points
└── README.md                this file
```

## Architecture in short

```
            +-----------------+
 keyboard → |   cli.Shell     |  parses the line, finds the Command, runs it, logs the result
            +--------+--------+
                     | uses the FileSystem interface
            +--------v--------+        +----------------------+
            | TrackedFileSystem| ----> | db.* DAOs  (JDBC)    | ---> MySQL: logs, versions, trash, settings
            |   (decorator)   |        +----------------------+
            +--------+--------+
                     | delegates the real work
          +----------+-----------+
          v                      v
  VirtualFileSystem        LocalFileSystem
    (in memory)             (java.nio.file)
```

- The commands and the shell only know the `FileSystem` interface, so both storage modes work identically.
- `TrackedFileSystem` wraps either implementation (decorator pattern) and adds the database features, so
  `VirtualFileSystem` and `LocalFileSystem` contain no database code.
- The `db` package only uses `java.sql`; the MySQL driver is found at run time from the URL, so the
  code compiles without any extra library.

## What changed from the previous version

- **Removed the GUI**: the Swing file explorer (`gui` package), the `--gui`/`--cli` options, the GUI window
  settings and the "GUI" log source are gone. The program is terminal only.
- **MySQL only**: SQLite and PostgreSQL support was removed. The default connection is now MySQL
  (`jdbc:mysql://localhost:3306/afpfs`), the driver is MySQL Connector/J, and the table definitions use MySQL types.
- Everything else (package layout, classes, commands, behaviour) is unchanged.
- Added `COMMANDS.md`, this README, `database/`, and Windows `.bat` scripts.

## Troubleshooting

| Problem | Solution |
|---|---|
| `Is the MySQL server running?` | Start MySQL (macOS: System Settings → MySQL, or `brew services start mysql`) and check the port in `db.url`. |
| `Wrong MySQL user or password` | Fix `db.user` / `db.password` in `afpfs-db.properties`; test the same login in Workbench. |
| `The MySQL JDBC driver is missing` | `./get-driver.sh`, or download Connector/J (Platform Independent) from dev.mysql.com and copy the jar into `lib/`. |
| `Permission denied: ./run.sh` | `chmod +x *.sh` |
| `javac: command not found` | You have a JRE only. Install a JDK 21 (see Requirements). |
| Stale classes after editing code | `./build.sh` again (or delete `bin/`; `run.sh` rebuilds when `bin/` is missing). |
