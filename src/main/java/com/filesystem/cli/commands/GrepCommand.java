package com.filesystem.cli.commands;

import com.filesystem.cli.Command;
import com.filesystem.cli.CommandContext;
import com.filesystem.cli.SearchEngine;

import java.util.ArrayList;
import java.util.List;

public class GrepCommand implements Command {
    @Override
    public String getName() {
        return "grep";
    }

    @Override
    public List<String> getAliases() {
        return List.of("rg");
    }

    @Override
    public String getDescription() {
        return "Searches text inside files or recursively through a directory.";
    }

    @Override
    public String getUsage() {
        return "grep [-r] [-i] [-E] [-l] [-c] [-N] [-m <max>] <pattern> [path]";
    }

    @Override
    public void execute(String[] args, CommandContext ctx) throws Exception {
        if (args.length == 0) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        SearchEngine.Query query = new SearchEngine.Query();
        List<String> positional = new ArrayList<>();

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "-r", "-R", "--recursive" -> query.recursive(true);
                case "-i", "--ignore-case" -> query.caseInsensitive(true);
                case "-E", "--regexp" -> query.regex(true);
                case "-l", "--files-with-matches" -> query.filesWithMatches(true);
                case "-c", "--count" -> query.showCounts(true);
                case "-N", "--no-line-number" -> query.showLineNumbers(false);
                case "-m", "--max-count" -> {
                    if (i + 1 >= args.length) {
                        ctx.getErr().println("Error: -m requires a number.");
                        return;
                    }
                    try {
                        query.maxMatches(Integer.parseInt(args[++i]));
                    } catch (NumberFormatException e) {
                        ctx.getErr().println("Invalid max count: " + args[i]);
                        return;
                    }
                }
                default -> positional.add(arg);
            }
        }

        if (positional.isEmpty()) {
            ctx.getErr().println("Usage: " + getUsage());
            return;
        }

        // Fixed-string matching is the default so a pattern like "C++" or "1.0" means
        // what the user typed; -E opts into regex.
        String pattern = positional.get(0);
        String path = positional.size() > 1 ? positional.get(1) : null;

        SearchEngine.Result result = SearchEngine.search(ctx.getFileSystem(), path, pattern, query);

        if (result.matches().isEmpty()) {
            ctx.getOut().println("No matches found for: " + pattern);
            return;
        }

        String lastPath = null;
        for (SearchEngine.Match match : result.matches()) {
            if (query.isFilesWithMatches()) {
                ctx.getOut().println("  " + match.path());
            } else if (query.isShowCounts()) {
                ctx.getOut().printf("  %-6d  %s%n", match.lineNumber(), match.path());
            } else {
                if (!match.path().equals(lastPath)) {
                    ctx.getOut().println(match.path() + ":");
                    lastPath = match.path();
                }
                if (query.isShowLineNumbers()) {
                    ctx.getOut().printf("    %4d: %s%n", match.lineNumber(), match.line());
                } else {
                    ctx.getOut().println("    " + match.line());
                }
            }
        }

        int files = query.isFilesWithMatches() || query.isShowCounts() ? result.matches().size() : countedFiles(result);
        if (query.isFilesWithMatches()) {
            ctx.getOut().println(files + " file(s) contain \"" + pattern + "\".");
        } else if (query.isShowCounts()) {
            int total = 0;
            for (SearchEngine.Match m : result.matches()) {
                total += m.lineNumber();
            }
            ctx.getOut().println(total + " match(es) in " + files + " file(s).");
        } else {
            ctx.getOut().println(result.matches().size() + " match(es) in " + files
                    + " file(s) for \"" + pattern + "\".");
        }

        if (result.truncated()) {
            ctx.getErr().println("Search stopped after " + query.getMaxMatches()
                    + " matches. Raise the limit with -m <max>.");
        }
        if (result.skippedLargeFiles() > 0) {
            ctx.getErr().println("Skipped " + result.skippedLargeFiles() + " file(s) larger than "
                    + (SearchEngine.MAX_FILE_SIZE / 1024 / 1024) + " MB.");
        }
    }

    private static int countedFiles(SearchEngine.Result result) {
        return (int) result.matches().stream().map(SearchEngine.Match::path).distinct().count();
    }
}
