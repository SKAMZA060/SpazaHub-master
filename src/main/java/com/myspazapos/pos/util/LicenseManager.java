package com.myspazapos.pos.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;

public class LicenseManager {

    private static final String FILE_NAME = ".spazahub_license.dat";
    private static final Path PATH = Paths.get(System.getProperty("user.home"), FILE_NAME);

    // Save with all fields (8 lines)
    public static void saveLicenseData(String key, String owner, String shop, 
                                       int ownerId, String email, 
                                       String expiry, boolean active, String token) throws IOException {
        // A missing token must stay blank: writing the string "null" made getApiToken() return a
        // non-empty value, so the app skipped onboarding and then failed every call with a 401.
        String safeToken = token == null ? "" : token.trim();
        String content = key + "\n" + owner + "\n" + shop + "\n" + ownerId + "\n" 
                       + email + "\n" + expiry + "\n" + active + "\n" + safeToken;
        Files.writeString(PATH, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        System.out.println("✅ License saved successfully!");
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
            String[] updated = new String[8];
            System.arraycopy(lines, 0, updated, 0, Math.min(lines.length, 7));
            if (updated[6] == null) {
                updated[6] = "true";
            }
            updated[7] = token.trim();
            Files.writeString(PATH, String.join("\n", updated),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            System.out.println("✅ API token refreshed and saved.");
        } catch (IOException e) {
            System.out.println("⚠️ Could not persist the refreshed token: " + e.getMessage());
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

    public static String getApiToken() {
        try {
            if (!isLicenseSaved()) return null;
            String[] lines = getSavedData();
            if (lines.length >= 8) {
                return lines[7].trim();  // ✅ Index 7 = token
            }
            return null;
        } catch (IOException e) {
            return null;
        }
    }

    public static boolean isLicenseValid() {
        try {
            if (!isLicenseSaved()) {
                System.out.println("❌ No license file found");
                return false;
            }
            
            // Debug: what we can safely report. The file also holds a live API token, so it is
            // never dumped to the console/log.
            String[] lines = getSavedData();
            System.out.println("📄 License file found (" + lines.length + " fields)");
            
            int ownerId = getOwnerId();
            if (ownerId == -1) {
                System.out.println("❌ No ownerId found in license");
                return false;
            }
            
            if (!isActive()) {
                System.out.println("❌ License is inactive");
                return false;
            }
            
            String expiry = getExpiryDate();
            if (expiry == null || expiry.isEmpty()) {
                System.out.println("❌ No expiry date found in license");
                return false;
            }
            
            try {
                LocalDate expiryDate = LocalDate.parse(expiry);
                boolean isValid = expiryDate.isAfter(LocalDate.now());
                if (!isValid) {
                    System.out.println("❌ License expired on: " + expiry);
                } else {
                    System.out.println("✅ License valid until: " + expiry);
                }
                return isValid;
            } catch (Exception e) {
                System.out.println("❌ Failed to parse expiry date: " + expiry);
                return false;
            }
            
        } catch (Exception e) {
            e.printStackTrace();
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
        System.out.println("🗑️ License file cleared");
    }
}