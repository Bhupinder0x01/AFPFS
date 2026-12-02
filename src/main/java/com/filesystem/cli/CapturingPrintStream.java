package com.filesystem.cli;

import java.io.PrintStream;
import java.util.Locale;

/**
 * Passes everything through to the real error stream but remembers what was printed, so the shell
 * can log commands that report a problem (e.g. "File not found") without throwing an exception.
 */
class CapturingPrintStream extends PrintStream {
    private final PrintStream target;
    private final StringBuilder captured = new StringBuilder();

    CapturingPrintStream(PrintStream target) {
        super(target, true);
        this.target = target;
    }

    void reset() {
        captured.setLength(0);
    }

    /** First non-empty line printed since the last reset, or null if nothing was printed. */
    String firstLine() {
        for (String line : captured.toString().split("\\R")) {
            if (!line.isBlank()) {
                return line.trim();
            }
        }
        return null;
    }

    private void note(String text) {
        captured.append(text);
    }

    @Override public void print(boolean b) { note(String.valueOf(b)); target.print(b); }
    @Override public void print(char c) { note(String.valueOf(c)); target.print(c); }
    @Override public void print(int i) { note(String.valueOf(i)); target.print(i); }
    @Override public void print(long l) { note(String.valueOf(l)); target.print(l); }
    @Override public void print(float f) { note(String.valueOf(f)); target.print(f); }
    @Override public void print(double d) { note(String.valueOf(d)); target.print(d); }
    @Override public void print(char[] s) { note(new String(s)); target.print(s); }
    @Override public void print(String s) { note(String.valueOf(s)); target.print(s); }
    @Override public void print(Object o) { note(String.valueOf(o)); target.print(o); }

    @Override public void println() { note("\n"); target.println(); }
    @Override public void println(boolean b) { note(b + "\n"); target.println(b); }
    @Override public void println(char c) { note(c + "\n"); target.println(c); }
    @Override public void println(int i) { note(i + "\n"); target.println(i); }
    @Override public void println(long l) { note(l + "\n"); target.println(l); }
    @Override public void println(float f) { note(f + "\n"); target.println(f); }
    @Override public void println(double d) { note(d + "\n"); target.println(d); }
    @Override public void println(char[] s) { note(new String(s) + "\n"); target.println(s); }
    @Override public void println(String s) { note(s + "\n"); target.println(s); }
    @Override public void println(Object o) { note(o + "\n"); target.println(o); }

    @Override
    public PrintStream format(String format, Object... args) {
        note(String.format(format, args));
        target.format(format, args);
        return this;
    }

    @Override
    public PrintStream format(Locale l, String format, Object... args) {
        note(String.format(l, format, args));
        target.format(l, format, args);
        return this;
    }

    @Override
    public void write(int b) {
        note(String.valueOf((char) b));
        target.write(b);
    }

    @Override
    public void write(byte[] buf, int off, int len) {
        note(new String(buf, off, len));
        target.write(buf, off, len);
    }

    @Override
    public void flush() {
        target.flush();
    }

    @Override
    public void close() {
        // never close the real error stream
    }
}
