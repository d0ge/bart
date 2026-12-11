package burp.bart;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

public class ProgressLogger {
    private static final String RESET = "\033[0m";
    private static final String BOLD = "\033[1m";

    private static final java.util.Map<String, String> COLORS = new java.util.HashMap<>();

    static {
        COLORS.put("WORKER", "\033[33m");
        COLORS.put("VALIDATOR", "\033[35m");
        COLORS.put("COMPACT", "\033[90m");
        COLORS.put("INFO", "\033[32m");
        COLORS.put("ERROR", "\033[31m");
        COLORS.put("DEBUG", "\033[90m");
    }

    private final boolean noColor;
    private final boolean debugEnabled;
    private final long startTime;
    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm:ss");

    public final AtomicInteger taskCount = new AtomicInteger();
    public final AtomicInteger tasksCompleted = new AtomicInteger();

    public ProgressLogger(String planName, boolean noColor, boolean debug) {
        this.noColor = noColor;
        this.debugEnabled = debug;
        this.startTime = System.currentTimeMillis();
    }

    private synchronized void write(String phase, String message) {
        String ts = LocalTime.now().format(fmt);
        if (noColor) {
            System.out.println("[" + ts + "] [" + phase + "] " + message);
        } else {
            String color = COLORS.getOrDefault(phase, "");
            System.out.println(color + BOLD + "[" + ts + "] [" + phase + "]" + RESET + " " + message);
        }
        System.out.flush();
    }

    public void worker(String message)    { write("WORKER", message); }
    public void validator(String message) { write("VALIDATOR", message); }
    public void compact(String message)   { write("COMPACT", message); }
    public void info(String message)      { write("INFO", message); }
    public void error(String message)     { write("ERROR", message); }

    public void debug(String message) {
        if (debugEnabled) write("DEBUG", message);
    }

    public void stream(String phase, String text) {
        // no-op: streaming output suppressed
    }

    public void summary() {
        long elapsed = (System.currentTimeMillis() - startTime) / 1000;
        long h = elapsed / 3600;
        long m = (elapsed % 3600) / 60;
        long s = elapsed % 60;
        info(String.format("Completed %d/%d tasks in %02d:%02d:%02d", tasksCompleted.get(), taskCount.get(), h, m, s));
    }

    public void close() {}
}
