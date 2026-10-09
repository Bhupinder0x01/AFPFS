package com.filesystem.cli;

import java.util.ArrayList;
import java.util.List;

/**
 * Ring buffer of executed shell lines with {@code !!} and {@code !N} recall.
 *
 * History stores what the user actually typed, before alias expansion, so
 * {@code history} shows the original line and re-running it expands aliases again.
 *
 * Entry numbers are absolute: they are assigned when a command runs and stay valid
 * even after older entries fall out of the buffer, so {@code !42} either replays
 * command 42 or reports that it has been forgotten.
 */
public final class CommandHistory {

    public static final int DEFAULT_CAPACITY = 100;

    private final List<String> entries;
    private final int capacity;

    /** Number of {@code entries.get(0)}; 1-based. */
    private int baseNumber = 1;

    public CommandHistory() {
        this(DEFAULT_CAPACITY);
    }

    public CommandHistory(int capacity) {
        this.capacity = Math.max(1, capacity);
        this.entries = new ArrayList<>();
    }

    public synchronized void add(String line) {
        if (line == null || line.trim().isEmpty()) {
            return;
        }
        entries.add(line);
        if (entries.size() > capacity) {
            entries.remove(0);
            baseNumber++;
        }
    }

    /**
     * Expand a recall token.
     *
     * @return the stored line, or null when the token is not a recall or has no match
     */
    public synchronized String recall(String token) {
        if (token == null || token.length() < 2 || token.charAt(0) != '!') {
            return null;
        }

        // Recalls run before the invoking line is stored, so the newest entry is always
        // "the previous command", exactly like bash's !!.
        if (token.equals("!!")) {
            return entryAt(newestNumber());
        }

        String rest = token.substring(1);

        if (rest.charAt(0) == '-') {
            try {
                int back = Integer.parseInt(rest.substring(1));
                if (back < 0) {
                    return null;
                }
                return entryAt(newestNumber() - back);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        if (isInteger(rest)) {
            return entryAt(Integer.parseInt(rest));
        }

        // !string replays the most recent entry that starts with that text.
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entries.get(i).startsWith(rest)) {
                return entries.get(i);
            }
        }
        return null;
    }

    /** Entries newest-last, matching the order {@code history} prints. */
    public synchronized List<HistoryEntry> list(int lastN) {
        int count = lastN <= 0 ? entries.size() : Math.min(lastN, entries.size());
        List<HistoryEntry> result = new ArrayList<>(count);
        for (int i = entries.size() - count; i < entries.size(); i++) {
            result.add(new HistoryEntry(baseNumber + i, entries.get(i)));
        }
        return result;
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized int newestNumber() {
        return entries.isEmpty() ? 0 : baseNumber + entries.size() - 1;
    }

    public synchronized void clear() {
        entries.clear();
        baseNumber = 1;
    }

    private String entryAt(int number) {
        int index = number - baseNumber;
        if (index < 0 || index >= entries.size()) {
            return null; // evicted, or never ran
        }
        return entries.get(index);
    }

    private static boolean isInteger(String text) {
        if (text.isEmpty()) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /** A numbered history line. */
    public record HistoryEntry(int number, String line) {
    }
}
