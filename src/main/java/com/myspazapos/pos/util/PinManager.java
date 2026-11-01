package com.myspazapos.pos.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * The manager PIN that guards settings and money-changing actions on the till.
 *
 * <p>A till sits unattended behind a counter. Anyone who can reach it could otherwise open Settings,
 * change the server address, re-point the printer, or read the licence. The PIN is what separates
 * "a cashier is signed in" from "the owner is standing here".
 *
 * <p>Stored as PBKDF2-HMAC-SHA256 with a per-install random salt and 210 000 iterations, never as
 * the PIN itself and never reversibly. The stored form is compared in constant time, so an attacker
 * cannot learn the PIN one character at a time by timing the check.
 *
 * <p>The PIN is deliberately local: it protects this terminal's configuration, which is a physical
 * concern. Account access is still the server's business.
 */
public final class PinManager {

    private static final String KEY = "security.pin";

    /**
     * Iterations. Chosen to cost roughly a tenth of a second on the kind of hardware a till runs,
     * which is invisible to a person typing a PIN and expensive in bulk.
     */
    private static final int ITERATIONS = 210_000;

    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    /** Minimum length. Four digits on a device behind a counter is already a real barrier. */
    public static final int MIN_LENGTH = 4;

    private PinManager() {
    }

    /** True when a PIN has been set on this till. */
    public static boolean isSet() {
        return AppConfig.get(KEY, null) != null;
    }

    /**
     * Sets or replaces the PIN.
     *
     * @throws IllegalArgumentException when the PIN is too short or not numeric
     * @throws IOException when it cannot be persisted
     */
    public static void set(String pin) throws IOException {
        validate(pin);
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        byte[] hash = derive(pin, salt, ITERATIONS);
        AppConfig.set(KEY, "pbkdf2$" + ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash));
        Log.info("Manager PIN set on this till");
    }

    /**
     * Checks a typed PIN.
     *
     * <p>Returns false for a blank entry and for a till with no PIN, rather than throwing: a locked
     * state and a wrong PIN look the same to the person typing, and both simply do not open.
     */
    public static boolean verify(String pin) {
        if (pin == null || pin.isEmpty() || !isSet()) {
            return false;
        }
        try {
            String[] parts = AppConfig.get(KEY, "").split("\\$");
            if (parts.length != 4 || !"pbkdf2".equals(parts[0])) {
                return false;
            }
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = derive(pin, salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            // A stored value we cannot read is treated as "does not match", never as "open".
            Log.warn("Could not verify the manager PIN: " + e.getMessage());
            return false;
        }
    }

    /** Removes the PIN, so Settings opens without one again. */
    public static void clear() throws IOException {
        AppConfig.set(KEY, null);
        Log.info("Manager PIN removed from this till");
    }

    /** How long an unlocked session lasts before the PIN is asked for again, in minutes. */
    public static int idleLockMinutes() {
        return AppConfig.getInt("security.lock.minutes", 15);
    }

    public static void setIdleLockMinutes(int minutes) throws IOException {
        AppConfig.setInt("security.lock.minutes", Math.max(0, minutes));
    }

    public static void validate(String pin) {
        if (pin == null || pin.length() < MIN_LENGTH) {
            throw new IllegalArgumentException("The PIN must be at least " + MIN_LENGTH + " digits.");
        }
        for (char c : pin.toCharArray()) {
            if (!Character.isDigit(c)) {
                throw new IllegalArgumentException("The PIN must be digits only.");
            }
        }
    }

    private static byte[] derive(String pin, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS);
            try {
                return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(spec).getEncoded();
            } finally {
                spec.clearPassword();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Cannot derive a PIN hash: " + e.getMessage(), e);
        }
    }
}
