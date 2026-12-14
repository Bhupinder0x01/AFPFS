# AFPFS - Advanced File Processing File System

AFPFS is a file system manager written in pure Java 21 with no external dependencies. It has an interactive command-line shell and a Swing graphical file explorer, and works on two storage backends.

![AFPFS Preview](https://i.postimg.cc/zGgNxPWf/Gemini-Generated-Image-x6ugqmx6ugqmx6ug.png)


## Features

- **Virtual Storage (VFS):** an in-memory file system with directories, files, permissions, sizes and timestamps. Nothing touches your computer, and data is lost on exit.
- **Local Storage:** manages the real files on your machine through `java.nio.file`.
- **Trash:** `rm -t`, `trash`, `restore` and `purge` give every backend a recoverable trash instead of permanent deletion.
- **Content search:** `grep` searches inside files and recursively through trees, with regex, case-insensitive, list and count modes.
- **Archives:** `zip` and `unzip` create, list and extract `.zip` archives in either storage.
- **History and aliases:** `history` with `!!` / `!<number>` / `!<text>` recall, plus `alias` / `unalias` shortcuts.
- **CLI shell:** Unix-style commands.
- **GUI explorer:** folder tree, file table, search, built-in text/code editor, drag and drop, and opening documents in the system's default app.
- **Cross-platform:** runs on macOS, Linux and Windows.

## Requirements

Java JDK 21 or higher. On macOS: `brew install openjdk@21`.

## Build and Run

```
chmod +x *.sh      # first time only
./build.sh         # compile into bin/
./run.sh           # CLI shell (virtual file system)
./run.sh --gui     # GUI explorer
./run.sh --local   # use the real file system
```

Options can be combined, e.g. `./run.sh --gui --local`.

| Option | Description |
|---|---|
| `--cli`, `-c` | Interactive shell (default) |
| `--gui`, `-g` | Swing GUI |
| `--vfs` | Virtual file system (default) |
| `--local` | Real file system |
| `--exec`, `-e <cmd>` | Run one command and exit |
| `--help`, `-h` | Show usage |

Maven alternative: `mvn package`, then `java -jar target/afpfs-1.0.0.jar`.

## Shell Commands

Type `help` for the list, or `help <command>` for details.

| Category | Commands |
|---|---|
| Navigate | `pwd`, `cd`, `ls`, `tree` |
| Create | `mkdir`, `touch`, `write` |
| Read | `cat`, `stat`, `du` |
| Modify | `cp`, `mv`, `rm` |
| Search | `find`, `grep` |
| Trash | `trash`, `trashlist`, `restore`, `purge`, `rm -t` |
| Archives | `zip`, `unzip` |
| Transfer | `upload`, `download` |
| History | `history`, `alias`, `unalias`, `!!`, `!<number>` |
| Other | `mode`, `clear`, `exit` |

### Trash

Deletion is recoverable. `trash <path>` (or `rm -t`) moves items into the trash; in
virtual storage that is a hidden `/.trash` directory, in local storage it is
`~/.afpfs-trash`. The ledger survives `mode` switches, so an item trashed in VFS is
still listed while you are in Local storage.

```
trash notes.txt              # -> Trashed: ... (id VFS#1)
trashlist                    # table of ids, sizes and original paths
restore VFS#1                # back to the original location
restore VFS#1 --as new.txt   # restore under a different name
restore VFS#1 --to /somewhere
purge VFS#1                  # permanent
purge -a                     # empty the trash
```

### Search

`grep` matches inside a single file or, with `-r`, through a whole tree. Fixed
strings are the default; `-E` enables regex. Binary files are skipped, not fatal.

```
grep -r -i error              # case-insensitive, everywhere under the cwd
grep -r -E 'public\s+class' src
grep -r -l TODO               # just the file names
grep -r -c error              # per-file match counts
grep -m 20 error log.txt      # stop after 20 matches
```

### Archives

```
zip backup.zip documents -r   # zip a directory tree
zip notes.zip notes.txt       # zip a single file
unzip backup.zip -l           # list contents
unzip backup.zip -d /restore  # extract somewhere
unzip backup.zip -d /restore -f   # overwrite existing files
```

Entries that would escape the extraction directory (`../`, absolute paths) are
rejected.

### History and aliases

```
history            # numbered list of recent commands
!!                 # replay the previous command
!5                 # replay command number 5
!-2                # replay two commands back
!grep              # replay the last command starting with 'grep'
alias ll = ls -l   # define a shortcut
ll src             # -> (alias) ls -l src
unalias ll
```

Aliases expand only the first token and are bounded, so an alias can never loop.
Recall lines record the resolved command, so chained recalls keep working.

## Project Structure

```
src/main/java/com/filesystem/
├── Main.java        entry point
├── core/            FileSystem interface, node models, exceptions, trash ledger
├── vfs/             in-memory file system
├── local/           real file system
├── cli/             shell, history, aliases, search engine, zip support, commands/
└── gui/             Swing file explorer
```

## Hardened Operations

Alongside the new features, several destructive paths were made safe:

- `mv x x` is a no-op instead of deleting the file (virtual storage used to copy then delete).
- `cp -r d d` and `mv d d/sub` are refused instead of recursing forever.
- `mkdir -p` on an existing directory succeeds, matching POSIX.
- `trash` and `restore` refuse to touch the root, the working directory, or anything already inside the trash.
- Shell tokenizing keeps backslashes inside single quotes literal, so regex patterns like `'\s+'` survive.

