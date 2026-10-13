package com.filesystem.cli;

import java.util.Collections;
import java.util.List;

public interface Command {
    String getName();

    default List<String> getAliases() {
        return Collections.emptyList();
    }

    String getDescription();

    String getUsage();

    void execute(String[] args, CommandContext ctx) throws Exception;
}
