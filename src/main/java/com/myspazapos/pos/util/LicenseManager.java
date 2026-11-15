package com.myspazapos.pos.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;

public class LicenseManager {

    private static final String FILE_NAME = ".myspazapos_license.dat";
    private static final String LEGACY_FILE_NAME = ".spazahub_license.dat";

    /**
     * The licence file, adopted from its old name the first time it is needed.
     *
     * <p>Renaming the product renamed the file. A shop that is already activated must not be sent
     * back to the activation screen - and could not be, offline - so the old file is moved into
     * place rather than ignored.
     */
    private static final Path PATH = adopt();

    private static Path adopt() {
        Path home = Paths.get(System.getProperty("user.home", "."));
        Path current = home.resolve(FILE_NAME);
        Path legacy = home.resolve(LEGACY_FILE_NAME);
        if (!Files.exists(current) && Files.exists(legacy)) {
            try {
                Files.move(legacy, current);
                Log.info("Adopted the existing activation from " + LEGACY_FILE_NAME);
            } catch (IOException e) {
                Log.warn("Could not move " + legacy + " to " + current + ": " + e.getMessage());
                return legacy;
            }
        }
        return current;
    }

    // Save with all fields (8 lines)
    public static void saveLicenseData(String key, String owner, String shop, 
                                       int ownerId, String email, 
                                       String expiry, boolean active, String token) throws IOException {
        // A missing token must stay blank: writing the string "null" made getApiToken() return a
        // non-empty value, so the app skipped onboarding and then failed every call with a 401.
        String safeToken = token == null ? "" : token.trim();
        // The token is a bearer credential that can read a shop's sales and confirm payments, so it
        // is encrypted before it reaches the disk. See SecretStore for why DPAPI is used on Windows.
        String sealed = SecretStore.isEncrypted(safeToken)
                ? safeToken : SecretStore.encrypt(safeToken);
        String content = key + "\n" + owner + "\n" + shop + "\n" + ownerId + "\n"
                       + email + "\n" + expiry + "\n" + active + "\n" + sealed;
        Files.writeString(PATH, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        SecretStore.restrictToOwner(PATH);
        Log.info("✅ License saved successfully!");
    }

    /**
     * Replaces only the cached API token, keeping the licence key and shop details intact.
     * Used when the server issues a fresh token because the previous one expired.
     */
    public static synchronized void updateApiToken(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            String[] lines = getSavedData();
            if (lines.length < 7) {
                return;
            }
            token = SecretStore.isEncrypted(token) ? token : SecretStore.encrypt(token);
            String[] updated = new String[8];
            System.arraycopy(lines, 0, updated, 0, Math.min(lines.length, 7));
            if (updated[6] == null) {
                updated[6] = "true";
            }
            updated[7] = token.trim();
            Files.writeString(PATH, String.join("\n", updated),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            SecretStore.restrictToOwner(PATH);
            Log.info("✅ API token refreshed and saved.");
        } catch (IOException e) {
            Log.warn("Could not persist the refreshed token: " + e.getMessage());
        }
    }

    public static String[] getSavedData() throws IOException {
        // -1 keeps trailing empty fields, so a blank token stays at index 7 instead of shifting.
        return Files.readString(PATH).split("\n", -1);
    }

    public static String getSavedLicenseKey() {
        try {
            if (!isLicenseSaved()) return null;
            String[] lines = getSavedData();
            if (lines.length >= 1) {
                String key = lines[0].trim();
                return key.isEmpty() ? null : key;
            }
            return null;
        } catch (IOException e) {
            return null;
        }
    }

    public static int getOwnerId() {
        try {
            if (!isLicenseSaved()) return -1;
            String[] lines = getSavedData();
            if (lines.length >= 4) {
                return Integer.parseInt(lines[3].trim());  // ✅ Index 3 = ownerId
            }
            return -1;
        } catch (IOException | NumberFormatException e) {
            return -1;
        }
    }

    public static String getExpiryDate() {
        try {
            if (!isLicenseSaved()) return null;
            String[] lines = getSavedData();
            if (lines.length >= 6) {
                return lines[5].trim();  // ✅ Index 5 = expiry date
            }
            return null;
        } catch (IOException e) {
            return null;
        }
    }

    public static boolean isActive() {
        try {
            if (!isLicenseSaved()) return false;
            String[] lines = getSavedData();
            if (lines.length >= 7) {
                return Boolean.parseBoolean(lines[6].trim());  // ✅ Index 6 = active
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    public static String getSavedEmail() {
        try {
            if (!isLicenseSaved()) return null;
            String[] lines = getSavedData();
            if (lines.length >= 5) {
                return lines[4].trim();  // ✅ Index 4 = email
            }
            return null;
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * The cached API token, decrypted.
     *
     * <p>Returns null rather than an empty string when the stored token cannot be read, so callers
     * that treat "a token is present" as "we are signed in" cannot be fooled by a corrupt or
     * unreadable value. A till in that state signs in again instead of failing every request with a
     * 401 it cannot explain.
     */
    public static String getApiToken() {
        try {
            if (!isLicenseSaved()) return null;
            String[] lines = getSavedData();
            if (lines.length >= 8) {
                String stored = lines[7] == null ? "" : lines[7].trim();
                if (stored.isEmpty()) {
                    return null;
                }
                String plain = SecretStore.decrypt(stored);
                return plain == null || plain.isEmpty() ? null : plain;
            }
            return null;
        } catch (IOException e) {
            return null;
        }
    }

    public static boolean isLicenseValid() {
        try {
            if (!isLicenseSaved()) {
                Log.info("❌ No license file found");
                return false;
            }
            
            // Debug: what we can safely report. The file also holds a live API token, so it is
            // never dumped to the console/log.
            String[] lines = getSavedData();
            Log.info("📄 License file found (" + lines.length + " fields)");
            
            int ownerId = getOwnerId();
            if (ownerId == -1) {
                Log.info("❌ No ownerId found in license");
                return false;
            }
            
            if (!isActive()) {
                Log.info("❌ License is inactive");
                return false;
            }
            
            String expiry = getExpiryDate();
            if (expiry == null || expiry.isEmpty()) {
                Log.info("❌ No expiry date found in license");
                return false;
            }
            
            try {
                LocalDate expiryDate = LocalDate.parse(expiry);
                boolean isValid = expiryDate.isAfter(LocalDate.now());
                if (!isValid) {
                    Log.warn("Licence expired on " + expiry);
                } else {
                    Log.info("Licence valid until " + expiry);
                }
                return isValid;
            } catch (Exception e) {
                Log.warn("Could not parse the expiry date: " + expiry);
                return false;
            }
            
        } catch (Exception e) {
            Log.error("Could not read the licence file", e);
            return false;
        }
    }

    /**
     * True only when the licence is genuinely unusable, as opposed to merely unreadable.
     *
     * <p>The difference decides whether an activation key gets destroyed. Expired, deactivated or
     * missing-critical-field means the shop must activate again - there is no path forward with what
     * is stored. A read error, a half-written file or a parse failure means we do not know, and the
     * safe answer to "we do not know" is to keep the key and let the shop retry.
     *
     * <p>Getting this wrong is expensive in one direction only: a shop that has to obtain its
     * activation key again is a shop that cannot trade today.
     */
    public static boolean isLicenseReallyInvalid() {
        try {
            if (!isLicenseSaved()) {
                return true;
            }
            int ownerId = getOwnerId();
            if (ownerId == -1) {
                // Nothing identifies the shop in the stored file, so nothing can be activated with.
                return true;
            }
            if (!isActive()) {
                return true;
            }
            String expiry = getExpiryDate();
            if (expiry == null || expiry.isEmpty()) {
                return true;
            }
            LocalDate expiryDate = LocalDate.parse(expiry);
            return !expiryDate.isAfter(LocalDate.now());
        } catch (Exception unreadable) {
            // We could not read it. That is not the same as it being invalid, and clearing it would
            // remove the only copy the shop has.
            Log.warn("Could not interpret the stored licence; keeping it: " + unreadable.getMessage());
            return false;
        }
    }

    public static boolean isLicenseSaved() {
        return Files.exists(PATH);
    }

    public static String getSavedLicense() throws IOException {
        return Files.readString(PATH).trim();
    }

    public static void clearLicense() throws IOException {
        Files.deleteIfExists(PATH);
        Log.info("🗑️ License file cleared");
    }
}