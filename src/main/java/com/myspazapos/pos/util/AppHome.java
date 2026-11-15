package com.myspazapos.pos.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Where this till keeps its files, and what those places were called before the product was renamed.
 *
 * <p>The folder used to be {@code ~/.spazahub}. Moving to {@code ~/.myspazapos} would strand
 * everything a shop already has on the terminal - the server address, the shop profile, the offline
 * sale queue, staged updates - and a till that quietly forgot its own configuration would look like
 * a broken machine at the counter. The first call therefore moves the old folder into place instead
 * of starting empty.
 *
 * <p>The old spelling still works for settings. {@code SPAZAHUB_SERVER_URL} and
 * {@code -Dspazahub.server.url} are read when the new name is absent, because they are baked into
 * desktop shortcuts, packaging scripts and installers that were written before the rename.
 */
public final class AppHome {

    /** The folder this version creates. */
    public static final String DIR_NAME = ".myspazapos";

    private static final String LEGACY_DIR_NAME = ".spazahub";
    private static final String PROPERTY_PREFIX = "myspazapos.";
    private static final String LEGACY_PROPERTY_PREFIX = "spazahub.";
    private static final String ENV_PREFIX = "MYSPAZAPOS_";
    private static final String LEGACY_ENV_PREFIX = "SPAZAHUB_";

    private static final AtomicReference<Path> RESOLVED = new AtomicReference<>();

    private AppHome() {
    }

    /** The till's own folder, created on first use and adopted from the old name if it exists. */
    public static Path dir() {
        Path known = RESOLVED.get();
        if (known != null) {
            return known;
        }
        synchronized (RESOLVED) {
            if (RESOLVED.get() != null) {
                return RESOLVED.get();
            }
            Path home = Paths.get(System.getProperty("user.home", "."));
            Path current = home.resolve(DIR_NAME);
            Path legacy = home.resolve(LEGACY_DIR_NAME);

            if (!Files.exists(current) && Files.isDirectory(legacy)) {
                try {
                    Files.move(legacy, current);
                    Log.info("Adopted the existing " + LEGACY_DIR_NAME + " folder as " + DIR_NAME);
                } catch (IOException e) {
                    // Leave the old folder alone rather than half-copying it. The till will start
                    // with defaults, and the old data is still there to be copied by hand.
                    Log.warn("Could not move " + legacy + " to " + current + ": " + e.getMessage());
                }
            }
            try {
                Files.createDirectories(current);
            } catch (IOException e) {
                Log.warn("Could not create " + current + ": " + e.getMessage());
            }
            RESOLVED.set(current);
            return current;
        }
    }

    /** A path inside the till's folder, made from as many segments as the caller needs. */
    public static Path resolve(String... segments) {
        Path path = dir();
        for (String segment : segments) {
            path = path.resolve(segment);
        }
        return path;
    }

    /**
     * A system property, under the new name first and the old one second.
     *
     * @return the value, or null when neither spelling is set
     */
    public static String property(String suffix) {
        String value = System.getProperty(PROPERTY_PREFIX + suffix);
        if (value != null) {
            return value;
        }
        return System.getProperty(LEGACY_PROPERTY_PREFIX + suffix);
    }

    /** As {@link #property}, read as a flag: absent is false. */
    public static boolean flag(String suffix) {
        return Boolean.parseBoolean(property(suffix));
    }

    /**
     * An environment variable, under the new name first and the old one second.
     *
     * @return the value, or null when neither spelling is set
     */
    public static String env(String suffix) {
        String value = System.getenv(ENV_PREFIX + suffix);
        if (value != null) {
            return value;
        }
        return System.getenv(LEGACY_ENV_PREFIX + suffix);
    }
}
