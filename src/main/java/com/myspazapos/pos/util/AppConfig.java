package com.myspazapos.pos.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * The till's local settings file.
 *
 * <p>One owner for {@code ~/.spazahub/config.properties}, because it was previously read in two
 * places with separate {@code Properties} objects - so a value saved by one screen was invisible to
 * the other until the app restarted.
 *
 * <p>Writes go through a temporary file and a move. A till losing power mid-save used to leave a
 * truncated properties file, which then read as "no configuration at all" and sent the shop back
 * through onboarding.
 */
public final class AppConfig {

    private static final Path FILE =
            Paths.get(System.getProperty("user.home"), ".spazahub", "config.properties");

    private static final Object LOCK = new Object();
    private static Properties cache;

    private AppConfig() {
    }

    /** The file this class owns, so a screen can show it to whoever needs to edit it by hand. */
    public static Path file() {
        return FILE;
    }

    public static String get(String key, String fallback) {
        synchronized (LOCK) {
            String value = load().getProperty(key);
            return value == null || value.isBlank() ? fallback : value.trim();
        }
    }

    public static boolean getBool(String key, boolean fallback) {
        String value = get(key, null);
        if (value == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(value) || "1".equals(value) || "yes".equalsIgnoreCase(value);
    }

    public static int getInt(String key, int fallback) {
        String value = get(key, null);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * Saves a value, or removes the key when the value is null or blank.
     *
     * @throws IOException when the file cannot be written, which the caller must surface - a
     *     setting that silently does not persist is worse than one that refuses to save
     */
    public static void set(String key, String value) throws IOException {
        synchronized (LOCK) {
            Properties current = load();
            if (value == null || value.isBlank()) {
                current.remove(key);
            } else {
                current.setProperty(key, value.trim());
            }
            store(current);
        }
    }

    public static void setBool(String key, boolean value) throws IOException {
        set(key, Boolean.toString(value));
    }

    public static void setInt(String key, int value) throws IOException {
        set(key, Integer.toString(value));
    }

    private static Properties load() {
        if (cache != null) {
            return cache;
        }
        Properties loaded = new Properties();
        if (Files.exists(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) {
                loaded.load(in);
            } catch (IOException e) {
                Log.warn("Could not read " + FILE.getFileName() + ": " + e.getMessage());
            }
        }
        cache = loaded;
        return cache;
    }

    private static void store(Properties properties) throws IOException {
        Files.createDirectories(FILE.getParent());
        Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(temp)) {
            properties.store(out, "MySpazaPOS till settings - edit with the Settings screen");
        }
        try {
            Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicUnsupported) {
            Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
        }
        // The file holds the terminal's identity and now its update channel, not secrets, but there
        // is no reason for another account on the machine to read it.
        SecretStore.restrictToOwner(FILE);
        cache = properties;
    }
}
