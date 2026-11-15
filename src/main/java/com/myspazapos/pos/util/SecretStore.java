package com.myspazapos.pos.util;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import com.myspazapos.pos.util.AppHome;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;

/**
 * Keeps the API token encrypted on disk instead of in the clear.
 *
 * <p>The till stores a bearer token that can read a shop's sales and confirm payments. It used to be
 * written as line eight of a plain text file in the user's home directory, so anyone who could read
 * that file - another account on the machine, a copied backup, a support engineer's screenshot -
 * had the shop's session.
 *
 * <p>On Windows, which is where tills actually run, the token is wrapped with DPAPI
 * ({@code CryptProtectData}). That is the right primitive: the operating system derives the key from
 * the logged-in user's credentials, so the ciphertext is useless on another machine and useless to
 * another Windows account. No key exists for us to leak, because we never hold one.
 *
 * <p>On other platforms there is no equivalent that works without a keystore prompt, so the fallback
 * is AES-GCM with a key file only the owning account can read. That is weaker - it defends against a
 * copied backup, not against malware running as the same user - and the class says so rather than
 * pretending otherwise.
 *
 * <p>Anything that fails to decrypt is treated as absent. A shop is asked to sign in again, which is
 * a small annoyance; guessing would be a security bug.
 */
public final class SecretStore {

    /** Marks a value as ciphertext, so plaintext from an older install is still recognised. */
    private static final String PREFIX = "enc:v1:";

    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_BYTES = 12;

    private static final Path KEY_FILE =
            AppHome.resolve(".store.key");

    private static final boolean WINDOWS =
            System.getProperty("os.name", "").toLowerCase().contains("win");

    private SecretStore() {
    }

    /** True when the value already looks like something this class produced. */
    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    /**
     * Encrypts a secret for storage.
     *
     * @return a prefixed, base64 payload; or the input unchanged when it is blank, because there is
     *     nothing to protect and an empty token must stay empty
     */
    public static String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return plaintext == null ? "" : plaintext;
        }
        if (isEncrypted(plaintext)) {
            return plaintext;
        }
        try {
            byte[] sealed = WINDOWS ? dpapiProtect(plaintext) : aesEncrypt(plaintext);
            return PREFIX + Base64.getEncoder().encodeToString(sealed);
        } catch (Exception e) {
            // Never fall back to plaintext: a silent downgrade is how the original problem happened.
            Log.error("Could not encrypt the stored secret; it will not be persisted", e);
            return "";
        }
    }

    /**
     * Recovers a stored secret.
     *
     * @return the plaintext, or an empty string when the value cannot be read - which the caller must
     *     treat as "no token", never as "token is fine"
     */
    public static String decrypt(String stored) {
        if (stored == null || stored.isEmpty()) {
            return "";
        }
        if (!isEncrypted(stored)) {
            // Plain text left by an older build. Accepted once so an existing till keeps working, and
            // re-encrypted the next time it is saved.
            return stored;
        }
        try {
            byte[] sealed = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            return WINDOWS ? dpapiUnprotect(sealed) : aesDecrypt(sealed);
        } catch (Exception e) {
            Log.warn("Stored secret could not be decrypted and will be discarded: " + e.getMessage());
            return "";
        }
    }

    // ------------------------------------------------------------------ Windows DPAPI

    private static byte[] dpapiProtect(String plaintext) {
        return com.sun.jna.platform.win32.Crypt32Util
                .cryptProtectData(plaintext.getBytes(StandardCharsets.UTF_8));
    }

    private static String dpapiUnprotect(byte[] sealed) {
        return new String(com.sun.jna.platform.win32.Crypt32Util.cryptUnprotectData(sealed),
                StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ fallback: AES-GCM

    private static byte[] aesEncrypt(String plaintext) throws GeneralSecurityException, IOException {
        SecretKey key = loadOrCreateKey();
        byte[] iv = new byte[GCM_IV_BYTES];
        new SecureRandom().nextBytes(iv);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

        byte[] out = new byte[iv.length + ciphertext.length];
        System.arraycopy(iv, 0, out, 0, iv.length);
        System.arraycopy(ciphertext, 0, out, iv.length, ciphertext.length);
        return out;
    }

    private static String aesDecrypt(byte[] sealed) throws GeneralSecurityException, IOException {
        SecretKey key = loadOrCreateKey();
        byte[] iv = new byte[GCM_IV_BYTES];
        byte[] ciphertext = new byte[sealed.length - GCM_IV_BYTES];
        System.arraycopy(sealed, 0, iv, 0, GCM_IV_BYTES);
        System.arraycopy(sealed, GCM_IV_BYTES, ciphertext, 0, ciphertext.length);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }

    private static synchronized SecretKey loadOrCreateKey() throws GeneralSecurityException, IOException {
        if (Files.exists(KEY_FILE)) {
            byte[] key = Base64.getDecoder().decode(Files.readString(KEY_FILE).trim());
            return new SecretKeySpec(key, "AES");
        }
        KeyGenerator generator = KeyGenerator.getInstance("AES");
        generator.init(256);
        SecretKey key = generator.generateKey();

        Files.createDirectories(KEY_FILE.getParent());
        Files.writeString(KEY_FILE, Base64.getEncoder().encodeToString(key.getEncoded()));
        restrictToOwner(KEY_FILE);
        Log.info("Created a local encryption key for stored secrets");
        return key;
    }

    // ------------------------------------------------------------------ file permissions

    /**
     * Makes a file readable only by its owner, where the platform supports it.
     *
     * <p>POSIX systems honour this directly. On Windows the equivalent ACL is inherited from the user
     * profile, which is already owner-only, so there is nothing to tighten here.
     */
    static void restrictToOwner(Path path) {
        try {
            if (Files.getFileStore(path).supportsFileAttributeView("posix")) {
                Files.setPosixFilePermissions(path, Set.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            }
        } catch (Exception e) {
            Log.warn("Could not restrict permissions on " + path.getFileName()
                    + ": " + e.getMessage());
        }
    }
}
