package com.myspazapos.pos.util;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The till's own log file.
 *
 * <p>Replaces {@code System.out.println} throughout the application. That was never useful: a
 * packaged app runs under {@code javaw.exe} on Windows, which has no console, so every diagnostic
 * message the app produced was written to nothing. The result was that "it opened the activation
 * screen again" could not be investigated at all.
 *
 * <p>Writes to {@code ~/.spazahub/logs/till-YYYY-MM-DD.log}, keeping a week. A line per write, no
 * buffering games: if the till is killed mid-sale, the last line it wrote still matters.
 *
 * <p>Deliberately minimal rather than pulling in a logging framework. The requirement is one file an
 * operator can email, not a logging configuration surface nobody will tune.
 */
public final class Log {

    private static final Logger FALLBACK = Logger.getLogger(Log.class.getName());
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final Path LOG_DIR =
            Paths.get(System.getProperty("user.home"), ".spazahub", "logs");

    /** Kept short on purpose: a week is enough to investigate a complaint from last week. */
    private static final int RETAIN_DAYS = 7;

    private static boolean initialised;

    private Log() {
    }

    public static void info(String message) {
        write("INFO", message, null);
    }

    public static void warn(String message) {
        write("WARN", message, null);
    }

    public static void error(String message, Throwable error) {
        write("ERROR", message, error);
    }

    /** Where the operator can find the file, for the diagnostics screen and support emails. */
    public static Path directory() {
        return LOG_DIR;
    }

    private static synchronized void write(String level, String message, Throwable error) {
        String line = LocalDateTime.now().format(STAMP) + " [" + level + "] " + message
                + (error == null ? "" : "\n" + stackTrace(error)) + System.lineSeparator();
        try {
            initialiseOnce();
            Files.write(pathForToday(), line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            // A log that throws would be worse than no log: fall back to java.util.logging, which a
            // launcher may still capture.
            FALLBACK.log(Level.WARNING, "Could not write to the till log: " + message, e);
        }
    }

    private static void initialiseOnce() throws IOException {
        if (initialised) {
            return;
        }
        Files.createDirectories(LOG_DIR);
        pruneOldLogs();
        initialised = true;
    }

    private static Path pathForToday() {
        return LOG_DIR.resolve("till-" + LocalDateTime.now().format(DAY) + ".log");
    }

    /**
     * Deletes logs older than the retention window.
     *
     * <p>Done on start rather than on a timer: a till runs for a day at a time, so once per launch is
     * often enough and costs nothing while trading.
     */
    private static void pruneOldLogs() {
        try (var files = Files.list(LOG_DIR)) {
            LocalDateTime cutoff = LocalDateTime.now().minusDays(RETAIN_DAYS);
            files.filter(path -> path.getFileName().toString().startsWith("till-"))
                    .filter(path -> lastModified(path).isBefore(cutoff))
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                            // A log we cannot delete is not worth failing a startup over.
                        }
                    });
        } catch (IOException ignored) {
            // Same reasoning: logging must never be the reason the till does not open.
        }
    }

    /** A file we cannot stat is treated as ancient, so it eventually goes away. */
    private static LocalDateTime lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toInstant()
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
        } catch (IOException unreadable) {
            return LocalDateTime.MIN;
        }
    }

    private static String stackTrace(Throwable error) {
        StringWriter writer = new StringWriter();
        error.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}
