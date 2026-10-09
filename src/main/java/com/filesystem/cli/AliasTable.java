package com.filesystem.cli;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Named command shortcuts, e.g. {@code alias ll = ls -l}.
 *
 * Expansion is single-pass and guarded against cycles: an alias may reference another
 * alias, but an alias that resolves to itself is rejected when defined, and expansion
 * is bounded so {@code alias a = a} or {@code a -> b -> a} can never spin.
 *
 * Quoting is preserved because {@link Shell#parseTokens} strips quotes afterwards;
 * expanding against the raw line keeps {@code alias g = "grep -r"} usable.
 */
public final class AliasTable {

    private static final int MAX_EXPANSION_DEPTH = 8;
    private static final int MAX_ALIASES = 200;

    private final Map<String, String> aliases = new LinkedHashMap<>();

    public synchronized void set(String name, String expansion) throws IllegalArgumentException {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Alias name must not be empty");
        }
        String key = name.trim();
        if (key.contains("=") || key.contains(" ")) {
            throw new IllegalArgumentException("Alias name must not contain spaces or '=': " + name);
        }
        if (key.startsWith("!")) {
            throw new IllegalArgumentException("Alias name must not start with '!': " + name);
        }
        if (expansion == null || expansion.trim().isEmpty()) {
            throw new IllegalArgumentException("Alias '" + key + "' has no expansion");
        }
        if (expansion.trim().equals(key)) {
            throw new IllegalArgumentException("Alias '" + key + "' cannot expand to itself");
        }
        if (aliases.size() >= MAX_ALIASES && !aliases.containsKey(key)) {
            throw new IllegalArgumentException("Alias limit reached (" + MAX_ALIASES + ")");
        }
        aliases.put(key, expansion.trim());
    }

    public synchronized boolean remove(String name) {
        return name != null && aliases.remove(name.trim()) != null;
    }

    public synchronized String get(String name) {
        return name == null ? null : aliases.get(name.trim());
    }

    public synchronized boolean isEmpty() {
        return aliases.isEmpty();
    }

    public synchronized int size() {
        return aliases.size();
    }

    /** Definition order, which is what {@code alias} with no arguments prints. */
    public synchronized List<Map.Entry<String, String>> list() {
        return new ArrayList<>(aliases.entrySet());
    }

    public synchronized void clear() {
        aliases.clear();
    }

    /**
     * Replace a leading alias token with its expansion.
     *
     * Only the first token is expanded, and chained aliases are followed up to a bound,
     * so {@code ll files} becomes {@code ls -l files}.
     */
    public synchronized String expand(String line) {
        if (line == null || line.isEmpty() || aliases.isEmpty()) {
            return line;
        }

        String current = line;
        for (int depth = 0; depth < MAX_EXPANSION_DEPTH; depth++) {
            int[] span = firstTokenSpan(current);
            if (span == null) {
                return current;
            }
            String head = current.substring(span[0], span[1]);
            String replacement = aliases.get(head);
            if (replacement == null) {
                return current;
            }
            String expanded = current.substring(0, span[0]) + replacement + current.substring(span[1]);
            if (expanded.equals(current)) {
                return current; // no progress: stop rather than loop
            }
            current = expanded;
        }
        return current;
    }

    /** True when the line's first token is a defined alias. */
    public synchronized boolean isAliasLine(String line) {
        int[] span = firstTokenSpan(line);
        return span != null && aliases.containsKey(line.substring(span[0], span[1]));
    }

    /** Start (inclusive) and end (exclusive) index of the first token, or null if none. */
    private static int[] firstTokenSpan(String line) {
        if (line == null) {
            return null;
        }
        int i = 0;
        while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
            i++;
        }
        int start = i;
        while (i < line.length() && !Character.isWhitespace(line.charAt(i))) {
            i++;
        }
        return i > start ? new int[]{start, i} : null;
    }
}
