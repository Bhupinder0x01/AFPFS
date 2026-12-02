package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.db.Database;
import com.filesystem.db.SettingsDao;

import java.util.List;
import java.util.Map;

public class ConfigCommand implements Command {
    @Override
    public String getName() {
        return "config";
    }

    @Override
    public List<String> getAliases() {
        return List.of("set", "settings");
    }

    @Override
    public String getDescription() {
        return "Shows or changes remembered settings (mode, last folders, hidden files).";
    }

    @Override
    public String getUsage() {
        return "config | config <key> | config <key> <value>";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) {
        if (!Database.isAvailable()) {
            ctx.getErr().println("Settings need the database, which is not available (see the warning above).");
            return;
        }
        if (args.length > 2) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        if (args.length == 0) {
            Map<String, String> saved = SettingsDao.all();
            ctx.getOut().printf("%-18s %-22s %s%n", "KEY", "VALUE", "MEANING");
            ctx.getOut().println("-".repeat(78));
            for (Map.Entry<String, String> known : SettingsDao.KNOWN_KEYS.entrySet()) {
                String value = saved.get(known.getKey());
                ctx.getOut().printf("%-18s %-22s %s%n", known.getKey(), value == null ? "(not set)" : value, known.getValue());
            }
            return;
        }

        String key = args[0];
        if (args.length == 1) {
            if (!SettingsDao.KNOWN_KEYS.containsKey(key)) {
                ctx.getErr().println(SettingsDao.validate(key, ""));
                return;
            }
            String value = SettingsDao.get(key);
            ctx.getOut().println(key + " = " + (value == null ? "(not set)" : value));
            return;
        }

        String value = args[1];
        String problem = SettingsDao.validate(key, value);
        if (problem != null) {
            ctx.getErr().println(problem);
            return;
        }
        SettingsDao.set(key, value);
        ctx.getOut().println(key + " = " + value);
        if (key.equals(SettingsDao.MODE)) {
            ctx.getOut().println("(used at the next start; use 'mode " + value + "' to switch now)");
        }
        ctx.setLogDetails("CONFIG", null, key + "=" + value);
    }
}
