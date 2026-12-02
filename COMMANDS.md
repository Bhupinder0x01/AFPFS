# AFPFS – Commands


> **AFPFS** = Advanced File Processing File System. A Java 21 command-line file manager with two
> storage backends (virtual in-memory and your real disk). Every action is also recorded in **MySQL
> through JDBC**: activity log, file versions, recycle bin and settings.

---

## Part 1 – How to run it (macOS)

### 1.1 One-time setup

| What | Command / action |
|---|---|
| Java 21 JDK | `brew install openjdk@21` then `sudo ln -sfn "$(brew --prefix openjdk@21)/libexec/openjdk.jdk" /Library/Java/JavaVirtualMachines/openjdk-21.jdk` |
| Check Java | `java -version` and `javac -version` (both must say 21 or higher) |
| MySQL Server | Either the installer from dev.mysql.com (remember the root password you set) or `brew install mysql` |
| MySQL Workbench | dev.mysql.com installer or `brew install --cask mysqlworkbench` |

### 1.2 Every time before the demo

1. **Start the MySQL server**
   - Installer version: *System Settings → MySQL → Start MySQL Server*
   - Homebrew version: `brew services start mysql`
2. **Open MySQL Workbench**, open your local connection (usually *Local instance MySQL80*), enter the
   root password. A green "connected" query tab means the server is up.
3. **Open Terminal** and go to the project:
   ```bash
   cd path/to/AFPFS-CLI
   chmod +x *.sh          # first time only
   ```
4. **Put your MySQL password** in `afpfs-db.properties` (`db.password=...`). This is the only file
   with connection details. If your root password is empty, leave `db.password=` empty.
5. **Build** (compiles the code and downloads the MySQL JDBC driver into `lib/` the first time;
   internet needed once):
   ```bash
   ./build.sh
   ```
6. **Run**:
   ```bash
   ./run.sh              # virtual (in-memory) file system  <- use this for the demo
   ./run.sh --local      # your real files on disk
   ```

You should see the banner and a prompt such as `[AFPFS:VFS] /home/user>`. If the database cannot be
reached you get **one** warning line (with a hint) and everything except log/versions/trash/config
still works. The first successful connection creates the `afpfs` database and its 4 tables by itself.

### 1.3 Start-up options

| Option | Meaning |
|---|---|
| *(none)* | Interactive shell. Continues in the mode and folder of the last session (stored in MySQL). |
| `--vfs` | Start in the virtual file system (overrides the saved mode). |
| `--local` | Start in the real file system (overrides the saved mode). |
| `--exec "<cmd>"` or `-e "<cmd>"` | Run one command and exit, e.g. `./run.sh --exec "tree -d 2 /home"`. Ignores saved state. |
| `--help` / `-h` | Show usage. |

### 1.4 Two storage modes

| Mode | Prompt | What it is | Persistence |
|---|---|---|---|
| **VFS** (virtual) | `[AFPFS:VFS]` | A tree of Java objects in memory with demo folders/files. Nothing touches your computer. | Files are lost on exit. Log, versions, trash and settings stay in MySQL. |
| **LOCAL** | `[AFPFS:LOCAL]` | Real files through `java.nio.file`. | Real files stay on disk. **`rm` really deletes** (but the content is first copied to the MySQL trash so you can restore it). |

Switch any time with `mode vfs` / `mode local`. Switching to `vfs` creates a fresh in-memory system.

**Safe local demo:** `mode local`, then `cd ~` (goes to your home folder), `mkdir afpfs-demo`, `cd afpfs-demo` and only work there.

---

## Part 2 – All commands and how they work

Type `help` for the list and `help <command>` for usage. Quote arguments with spaces:
`write notes.txt "hello world"`. Paths can be absolute (`/home/user/x`) or relative to the current folder.
Aliases are in brackets.

### 2.1 Navigate

| Command | Usage | Working |
|---|---|---|
| `pwd` | `pwd` | Prints the current folder. |
| `cd` | `cd <dir>` | Changes folder and prints the new path. With no argument it goes to home (`~`). The folder is saved in MySQL so the next session starts there. |
| `ls` [`dir`, `list`] | `ls [-a] [-l] [path]` | Lists a folder; folders end with `/`. `-l` adds permissions, size, modified time. `-a` also shows hidden files (names starting with `.`). `config show_hidden true` makes hidden files always visible. |
| `tree` | `tree [-d <maxDepth>] [path]` | Draws the folder tree. `-d 2` limits the depth. |

### 2.2 Create

| Command | Usage | Working |
|---|---|---|
| `mkdir` | `mkdir [-p] <dir>` | Creates a folder. `-p` also creates missing parent folders (`mkdir -p a/b/c`). |
| `touch` | `touch <file...>` | Creates an empty file. If it already exists, it is re-saved (updates the timestamp). |
| `write` [`echo`] | `write [-a] <file> <text...>` | Writes text (plus a newline) to a file, creating it if needed. Without `-a` it **overwrites**; with `-a` it **appends**. Overwriting saves the old content as a version in MySQL. |

### 2.3 Read

| Command | Usage | Working |
|---|---|---|
| `cat` | `cat <file...>` | Prints the contents of one or more files. |
| `stat` [`info`] | `stat <path>` | Name, full path, type, size, permissions, readable/writable/executable/hidden, times. |
| `du` | `du [path]` | Space used by a file or by a whole folder (human readable + bytes). |

### 2.4 Modify

| Command | Usage | Working |
|---|---|---|
| `cp` [`copy`] | `cp [-r] <source> <destination>` | Copies a file. Folders need `-r`. If the destination is an existing folder the copy goes inside it. An existing destination file is versioned first. |
| `mv` [`move`, `ren`, `rename`] | `mv <source> <destination>` | Moves or renames. Saved versions of the file follow it to the new name, so `restore` still works. |
| `rm` [`del`, `delete`] | `rm [-r] <path...>` | Deletes files/folders. A non-empty folder needs `-r`. **Before deleting, the content is copied into the MySQL `trash` table**, so it can be brought back. Over 50 MB or 5000 items it is deleted permanently (a message tells you). |

### 2.5 Search

| Command | Usage | Working |
|---|---|---|
| `find` [`search`] | `find <query> [startPath]` | Finds files/folders whose **name** contains the query, starting at the current folder or `startPath`. Prints type, size and path. |
| `grep` | `grep <pattern> <file>` | Prints the numbered lines of one file that contain the text (plain text match, not a regular expression). |

### 2.6 Transfer (between your Mac and AFPFS)

| Command | Usage | Working |
|---|---|---|
| `upload` [`import`] | `upload <host_source_path> [destination_path]` | Copies a **file from your Mac** into AFPFS (current folder by default). Folders are not accepted. Logged as `IMPORT` with the source path and size. |
| `download` [`export`] | `download <fs_source_path> <host_dest_path>` | Copies a file **from AFPFS to your Mac**; if the destination is a folder the file keeps its name. Logged as `EXPORT`. |

Example: `upload /Users/YOURNAME/Desktop/report.pdf /home/user/documents` and `download notes.txt /Users/YOURNAME/Desktop`.

> **Mac paths:** inside the AFPFS shell a `~` is understood only on its own (`cd ~`), not as `~/Desktop/...`.
> For Mac files type the full path (`/Users/YOURNAME/Desktop/file.txt`). Easy trick: drag the file from Finder
> into the Terminal window and the full path is pasted for you (spaces are handled).

### 2.7 Database commands (these read and write MySQL through JDBC)

| Command | Usage | Working |
|---|---|---|
| `log` [`history`] | `log [-n <count>] [--errors] [--file <path>] [--imports] [--exports] [--action <name>] [--clear]` | Shows the activity log from the `logs` table (default last 20). `--errors` only failures, `--file` one path, `--imports`/`--exports` uploads/downloads, `--action rm` one kind, `--clear` empties the table. Looking at the log is never itself logged. |
| `versions` | `versions <file>` | Lists saved older versions of a file (version number, time, size). Newest 10 are kept. |
| `restore` | `restore <file> [version]` | Puts an old version back (default: latest saved). The current content is saved as a new version first, so a restore can be undone. |
| `trash` [`bin`] | `trash` / `trash list` | Lists deleted items with an id. |
| | `trash restore <id> [new_path]` | Brings an item back to its original place, or to `new_path` / inside an existing folder. Refuses if something is already there. |
| | `trash purge <id>` | Permanently removes one item from the bin. |
| | `trash empty` | Permanently empties the bin (for the current mode). |
| `config` [`set`, `settings`] | `config` / `config <key>` / `config <key> <value>` | Shows or changes remembered settings. Keys: `mode` (vfs/local), `last_dir.vfs`, `last_dir.local`, `show_hidden` (true/false). |

### 2.8 Other

| Command | Usage | Working |
|---|---|---|
| `mode` | `mode [vfs\|local]` | Without argument shows the current mode; with an argument switches (`virtual`, `host`, `os` also accepted). |
| `help` [`?`] | `help [command]` | Command list or details for one command. |
| `clear` [`cls`] | `clear` | Clears the screen. |
| `exit` [`quit`, `q`] | `exit` | Leaves the shell. |

### 2.9 Things worth knowing

- **Versions** are only created when an existing file is **overwritten** (write without `-a`, upload over an existing file, cp/mv onto an existing file, restore). A brand-new file has no versions yet. If the new content equals the latest version, nothing is saved. Files over 10 MB are not versioned.
- **Trash and versions are kept per mode** (`vfs` and `local` have separate bins).
- **Log actions:** each command is logged under its own name in capitals (`PWD, CD, LS, MKDIR, TOUCH, WRITE, CP, MV, RM, CAT, STAT, FIND, GREP, MODE, ...`), except that transfers and database actions get a more specific name: `IMPORT`, `EXPORT`, `RESTORE`, `TRASH_RESTORE`, `TRASH_PURGE`, `TRASH_EMPTY`, `CONFIG`. Unknown or failed commands are logged with status `FAIL` and the error text. Use `log --action rm` (any of these names, any case) to filter.
- Without MySQL, `log`, `versions`, `restore`, `trash` and `config` print a message that the database is not available; every file command still works.

---

## Part 3 – Demo script (copy/paste, in order)

Start fresh: `./run.sh --vfs`. Run the *Workbench check* queries from Part 4 after each block to show the
data arriving in MySQL.

**A. Navigate and create**
```
pwd
ls -l
tree -d 2 /
mkdir -p projects/demo
cd projects/demo
touch empty.txt
write hello.txt "version one"
cat hello.txt
stat hello.txt
```
Point out: the prompt, the folder tree, permissions/size. *Workbench check:* `logs` table filling up.

**B. Versions (overwrite protection)**
```
write hello.txt "version two"
write hello.txt "version three"
versions hello.txt
restore hello.txt 1
cat hello.txt
versions hello.txt
```
Point out: the first `write` created the file (nothing to save yet), the next two each saved the previous text as a version, so
`versions` shows 2; restoring 1 brings back "version one", and the restore itself saved the current text as version 3 (so it can be undone). *Workbench check:* `versions` table, `CAST(content AS CHAR)`.

**C. Recycle bin**
```
mkdir old
write old/a.txt "important data"
rm old
rm -r old
trash
trash restore <id>
ls
```
Use the `ID` number that `trash` shows (it keeps counting up). Point out: `rm` on a non-empty folder asks for `-r`, the deleted folder is not gone but in the bin,
and `trash restore` rebuilds it. *Workbench check:* `trash` table (folder = several rows with one `batch_id`).

**D. Copy, move, search**
```
cp hello.txt copy.txt
mv copy.txt renamed.txt
find hello
find renamed /
grep one hello.txt
du /home
```

**E. Import / export with your Mac**
```
upload /Users/YOURNAME/Desktop/anyfile.txt
ls
download hello.txt /Users/YOURNAME/Desktop
log --imports --exports
```
Point out: `IMPORT` / `EXPORT` rows with host path and byte size.

**F. Errors are logged too**
```
cat does-not-exist.txt
rm nothing.txt
log --errors
```

**G. Log, settings, persistence**
```
log
log -n 5
log --action write
config
config show_hidden true
exit
```
Start again with `./run.sh` and show that you are back in the same folder (stored in the `settings` table).

**H. Real file system (optional, use a scratch folder!)**
```
mode local
cd ~
mkdir afpfs-demo
cd afpfs-demo
write note.txt "real file"
rm note.txt
trash
trash restore <id>
ls
```
Open Finder to show the real file being created, deleted and restored. Then `mode vfs`.

**I. One-shot mode (no interactive shell)**
```bash
./run.sh --exec "tree -d 2 /home"
./run.sh --exec "log -n 5"
```

---

## Part 4 – The MySQL side (for the JDBC part of the talk)

### 4.1 What is stored

Database `afpfs`, four tables (created automatically; `database/schema.sql` is the same thing by hand):

| Table | One row is… | Written by | Read by |
|---|---|---|---|
| `logs` | one command or file action (time, mode, CLI, action, path, OK/FAIL, message) | every command | `log` |
| `versions` | one old version of a file (path, version number, **content as LONGBLOB**, size, time) | any overwrite | `versions`, `restore` |
| `trash` | one deleted file/folder entry (original path, content BLOB, folder flag, batch id) | `rm` | `trash …` |
| `settings` | one remembered setting (key/value) | `cd`, `mode`, `config` | start-up, `config`, `ls` |

### 4.2 Show it in MySQL Workbench

Open `database/demo-queries.sql` in Workbench (*File → Open SQL Script*) and run a statement with
**Cmd+Enter**. The most useful ones:

```sql
USE afpfs;
SHOW TABLES;
SELECT id, FROM_UNIXTIME(ts DIV 1000) AS time, mode, action, path, status, message
  FROM logs ORDER BY id DESC LIMIT 20;
SELECT path, version_no, size, CAST(content AS CHAR) AS content_text FROM versions ORDER BY path, version_no DESC;
SELECT id, original_path, IF(is_dir,'dir','file') AS type, size FROM trash WHERE is_root = TRUE;
SELECT action, COUNT(*) AS times FROM logs GROUP BY action ORDER BY times DESC;
SELECT * FROM settings;
```

From Terminal instead of Workbench: `mysql -u root -p afpfs -e "SELECT action, path, status FROM logs ORDER BY id DESC LIMIT 10;"`
(with the installer version the client is at `/usr/local/mysql/bin/mysql`).

Reset between rehearsals (also restarts the ids at 1): `TRUNCATE TABLE logs; TRUNCATE TABLE versions; TRUNCATE TABLE trash; TRUNCATE TABLE settings;`

### 4.3 How JDBC is used (talking points)

| Idea | Where in the code |
|---|---|
| Connection from `DriverManager.getConnection(url, user, password)` | `db/Database.java` (one shared connection, opened on first use) |
| Connection settings in one file / system properties | `db/DbConfig.java`, `afpfs-db.properties` |
| Tables created with `CREATE TABLE IF NOT EXISTS` through a `Statement` | `Database.createSchema` |
| `PreparedStatement` with `?` parameters (no SQL injection, binary data via `setBytes`) | all `*Dao.java` classes |
| `ResultSet` mapped to Java records (`LogEntry`, `VersionInfo`, `TrashDao.Item`) | `LogDao`, `VersionDao`, `TrashDao` |
| **Transactions**: `setAutoCommit(false)`, `commit()`, `rollback()` – e.g. saving a version and pruning old ones, or putting a whole folder into the trash, is all-or-nothing | `Database.transaction` |
| DAO pattern: one class per table | `LogDao`, `VersionDao`, `TrashDao`, `SettingsDao` |
| Decorator pattern: `TrackedFileSystem` wraps the real `FileSystem` and adds versions/trash/logging without changing `VirtualFileSystem` or `LocalFileSystem` | `db/TrackedFileSystem.java` |
| Graceful degradation: if MySQL is down the app prints one warning and keeps working | `Database.execute` / `ensureOpen` |

### 4.4 Request flow (one command)

```
you type:  write hello.txt "hi"
  Shell.parseTokens()            -> command name + arguments
  CommandRegistry.get("write")   -> WriteCommand
  WriteCommand.execute()         -> fileSystem.writeFile(...)
     TrackedFileSystem.writeFile -> snapshot old content  -> VersionDao.save()   (INSERT into versions)
                                 -> VirtualFileSystem/LocalFileSystem.writeFile (the real work)
  Shell                          -> LogDao.add()           (INSERT into logs)
                                 -> SettingsDao.set()      (UPDATE/INSERT into settings: current folder)
```

---

## Part 5 – Quick troubleshooting during a presentation

| Symptom | Fix |
|---|---|
| `[AFPFS-DB] Database unavailable ... Is the MySQL server running?` | Start the server (System Settings → MySQL, or `brew services start mysql`), check the port in `db.url` (default 3306). |
| `... Wrong MySQL user or password` | Edit `db.user` / `db.password` in `afpfs-db.properties`. Test the same login in Workbench. |
| `... The MySQL JDBC driver is missing` | Run `./get-driver.sh` (needs internet) or download `mysql-connector-j-8.4.0.jar` manually into `lib/`. |
| `java: command not found` / wrong version | Install JDK 21 (see 1.1), open a new Terminal. |
| `Permission denied: ./run.sh` | `chmod +x *.sh` |
| `log`, `trash`… say "database is not available" | Same as the first row – everything else keeps working. |
| Want a clean demo | Run the `TRUNCATE TABLE ...` line from 4.2, then restart AFPFS. |
