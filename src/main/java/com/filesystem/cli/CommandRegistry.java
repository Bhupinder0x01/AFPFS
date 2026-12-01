package com.filesystem.cli;

import com.filesystem.cli.commands.*;

import java.util.*;

public class CommandRegistry {
    private final Map<String, Command> commands = new LinkedHashMap<>();
    private final Map<String, Command> aliases = new HashMap<>();

    public CommandRegistry() {
        registerDefaults();
    }

    private void registerDefaults() {
        register(new HelpCommand(this));
        register(new PwdCommand());
        register(new CdCommand());
        register(new LsCommand());
        register(new MkdirCommand());
        register(new TouchCommand());
        register(new CatCommand());
        register(new WriteCommand());
        register(new RmCommand());
        register(new TrashCommand());
        register(new TrashListCommand());
        register(new RestoreCommand());
        register(new PurgeCommand());
        register(new CpCommand());
        register(new MvCommand());
        register(new TreeCommand());
        register(new FindCommand());
        register(new StatCommand());
        register(new DuCommand());
        register(new GrepCommand());
        register(new ZipCommand());
        register(new UnzipCommand());
        register(new UploadCommand());
        register(new DownloadCommand());
        register(new ModeCommand());
        register(new HistoryCommand());
        register(new AliasCommand());
        register(new UnaliasCommand());
        register(new ClearCommand());
        register(new ExitCommand());
    }

    public void register(Command command) {
        commands.put(command.getName().toLowerCase(), command);
        for (String alias : command.getAliases()) {
            aliases.put(alias.toLowerCase(), command);
        }
    }

    public Command get(String name) {
        if (name == null) {
            return null;
        }
        String lower = name.toLowerCase();
        return commands.getOrDefault(lower, aliases.get(lower));
    }

    public Collection<Command> getAllCommands() {
        return Collections.unmodifiableCollection(commands.values());
    }
}
