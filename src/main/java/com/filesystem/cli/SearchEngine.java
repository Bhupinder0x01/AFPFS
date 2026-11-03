package com.filesystem.cli;

import com.filesystem.core.FSNodeInfo;
import com.filesystem.core.FileSystem;
import com.filesystem.core.FileSystemException;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Content search that walks a file system through the {@link FileSystem} interface only,
 * so one implementation serves both the virtual and the local backend.
 *
 * The raw interface does not provide a depth limit, a per-file size limit, binary
 * detection or a match predicate. Those live here instead of growing {@code FileSystem}
 * for the benefit of one command.
 */
public final class SearchEngine {

    /** Files larger than this are skipped rather than loaded into memory. */
    public static final long MAX_FILE_SIZE = 8L * 1024 * 1024;

    /** Guards against symlink loops and pathologically deep trees. */
    public static final int MAX_DEPTH = 64;

    /** A single hit: which file, which line, and the line's text. */
    public record Match(String path, int lineNumber, String line) {
    }

    /** Search outcome: the hits, plus whether limits had to clip the walk. */
    public record Result(List<Match> matches, boolean truncated, int skippedLargeFiles) {
    }

    /** Selects which files to visit and how hits are reported. */
    public static final class Query {
        private boolean recursive;
        private boolean regex;
        private boolean caseInsensitive;
        private boolean filesWithMatches;
        private boolean showCounts;
        private boolean showLineNumbers = true;
        private int maxMatches = 500;

        public Query recursive(boolean value) {
            this.recursive = value;
            return this;
        }

        public Query regex(boolean value) {
            this.regex = value;
            return this;
        }

        public Query caseInsensitive(boolean value) {
            this.caseInsensitive = value;
            return this;
        }

        public Query filesWithMatches(boolean value) {
            this.filesWithMatches = value;
            return this;
        }

        public Query showCounts(boolean value) {
            this.showCounts = value;
            return this;
        }

        public Query showLineNumbers(boolean value) {
            this.showLineNumbers = value;
            return this;
        }

        public Query maxMatches(int value) {
            this.maxMatches = Math.max(1, value);
            return this;
        }

        public boolean isRecursive() {
            return recursive;
        }

        public boolean isRegex() {
            return regex;
        }

        public boolean isCaseInsensitive() {
            return caseInsensitive;
        }

        public boolean isFilesWithMatches() {
            return filesWithMatches;
        }

        public boolean isShowCounts() {
            return showCounts;
        }

        public boolean isShowLineNumbers() {
            return showLineNumbers;
        }

        public int getMaxMatches() {
            return maxMatches;
        }
    }

    private SearchEngine() {
    }

    /**
     * @param rootPath a directory, or a single file to search. {@code null} means the
     *                 current directory.
     */
    public static Result search(FileSystem fs, String rootPath, String pattern, Query query)
            throws FileSystemException {
        if (pattern == null || pattern.isEmpty()) {
            throw new FileSystemException("Search pattern must not be empty");
        }

        Pattern regex = null;
        if (query.regex) {
            try {
                int flags = query.caseInsensitive ? Pattern.CASE_INSENSITIVE : 0;
                regex = Pattern.compile(pattern, flags);
            } catch (PatternSyntaxException e) {
                throw new FileSystemException("Invalid regex '" + pattern + "': " + e.getDescription());
            }
        }

        List<Match> matches = new ArrayList<>();
        Deque<DirTask> queue = new ArrayDeque<>();
        boolean truncated = false;
        int skippedLarge = 0;

        if (!fs.isDirectory(rootPath)) {
            // grep accepts a single file, so treat it as the only candidate.
            FSNodeInfo single = fs.getInfo(rootPath);
            if (single.getSize() > MAX_FILE_SIZE) {
                return new Result(matches, false, 1);
            }
            scanFile(fs, single, pattern, query, regex, matches);
            return new Result(matches, false, 0);
        }

        queue.add(new DirTask(fs.resolvePath(rootPath), 0));

        while (!queue.isEmpty() && !truncated) {
            DirTask task = queue.poll();
            for (FSNodeInfo entry : fs.listDirectory(task.path(), false)) {
                if (entry.isDirectory()) {
                    if (query.recursive && task.depth() + 1 <= MAX_DEPTH) {
                        queue.add(new DirTask(entry.getPath(), task.depth() + 1));
                    }
                    continue;
                }
                if (entry.getSize() > MAX_FILE_SIZE) {
                    skippedLarge++;
                    continue;
                }
                scanFile(fs, entry, pattern, query, regex, matches);
                if (matches.size() >= query.maxMatches) {
                    truncated = true;
                    break;
                }
            }
        }

        return new Result(matches, truncated, skippedLarge);
    }

    private static void scanFile(FileSystem fs, FSNodeInfo entry, String pattern, Query query,
                                 Pattern regex, List<Match> matches) {
        List<String> lines = readTextLines(fs, entry.getPath());
        if (lines == null) {
            return; // binary or unreadable: skip rather than abort the whole search
        }

        int hits = 0;
        for (int i = 0; i < lines.size(); i++) {
            if (matches(lines.get(i), pattern, query, regex)) {
                hits++;
                if (query.filesWithMatches || query.showCounts) {
                    continue;
                }
                matches.add(new Match(entry.getPath(), i + 1, lines.get(i)));
                if (matches.size() >= query.maxMatches) {
                    return;
                }
            }
        }

        if ((query.filesWithMatches || query.showCounts) && hits > 0) {
            // lineNumber carries the per-file hit count in summary modes.
            matches.add(new Match(entry.getPath(), hits, null));
        }
    }

    private static boolean matches(String line, String pattern, Query query, Pattern regex) {
        if (regex != null) {
            return regex.matcher(line).find();
        }
        if (query.caseInsensitive) {
            return line.toLowerCase().contains(pattern.toLowerCase());
        }
        return line.contains(pattern);
    }

    /**
     * @return the file's lines, or null when it is binary or unreadable. A decode
     *         failure must not abort the walk, which is what {@code Files.readString}
     *         does on the first non-UTF-8 byte.
     */
    private static List<String> readTextLines(FileSystem fs, String path) {
        byte[] bytes;
        try {
            bytes = fs.readBytes(path);
        } catch (FileSystemException | RuntimeException e) {
            return null;
        }
        if (looksBinary(bytes)) {
            return null;
        }
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
            List<String> lines = new ArrayList<>();
            for (String line : text.split("\r?\n", -1)) {
                lines.add(line);
            }
            return lines;
        } catch (CharacterCodingException | OutOfMemoryError e) {
            return null;
        }
    }

    /** A NUL byte in the first 8 KiB is the heuristic Unix tools use. */
    private static boolean looksBinary(byte[] bytes) {
        int limit = Math.min(bytes.length, 8192);
        for (int i = 0; i < limit; i++) {
            if (bytes[i] == 0) {
                return true;
            }
        }
        return false;
    }

    private record DirTask(String path, int depth) {
    }
}
