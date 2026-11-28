package edu.sit.tutoring.util;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Turning a password into the two Base64 strings that {@code users.csv} stores: a per-user
 * salt and a derived key.
 *
 * <p>PBKDF2 is used rather than SHA-256 on its own because a fast hash is a guess-per-
 * microsecond oracle: an attacker with the file tries billions of candidates a second. The
 * 120 000 iterations of A11 make each guess cost that much work, and the 16-byte salt means
 * two people with the same password still get different stored values, so one cracked
 * password says nothing about anyone else's row.
 *
 * <p>The plaintext never leaves this class. It is accepted as {@code char[]} rather than
 * {@code String} because a {@code String} cannot be wiped: it sits in the heap until the
 * collector runs, and could turn up in a heap dump. The array is cleared by the caller (or
 * by {@code PBEKeySpec.clearPassword()}), which is as much as Java lets an application do.
 *
 * <p>{@link #ITERATIONS} is a constant, not a column in the file. Changing it therefore
 * invalidates every stored hash — treat a change as a migration, and re-hash on next login.
 */
public final class PasswordUtil {

    /** The algorithm named in A11. Provided by every JDK 8+ without a dependency. */
    public static final String ALGORITHM = "PBKDF2WithHmacSHA256";

    /** Work factor: high enough to hurt an attacker, low enough to keep login instant. */
    public static final int ITERATIONS = 120_000;

    /** 256-bit derived key, i.e. 32 bytes once Base64-decoded. */
    public static final int KEY_LENGTH_BITS = 256;

    /** 16 random bytes per user (A11). */
    public static final int SALT_BYTES = 16;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getEncoder();
    private static final Base64.Decoder DECODER = Base64.getDecoder();

    private PasswordUtil() {
    }

    /** A fresh 16-byte salt. Never reuse one: that is what makes the salt a salt. */
    public static byte[] newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }

    /** The same salt as the Base64 text that goes into the CSV. */
    public static String newSaltBase64() {
        return ENCODER.encodeToString(newSalt());
    }

    /**
     * Derives the stored hash for a password and a salt.
     *
     * @param password the plaintext, as characters the caller can wipe
     * @param salt     the per-user salt, raw bytes
     * @return Base64 of the derived key — this is the only form that is ever persisted
     * @throws IllegalArgumentException if the password or salt is empty, which is a caller
     *                                  bug rather than something a user can trigger
     */
    public static String hash(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return ENCODER.encodeToString(factory.generateSecret(spec).getEncoded());
        } catch (NoSuchAlgorithmException | InvalidKeySpecException cause) {
            // Both mean the JDK cannot do PBKDF2 as configured — nothing to fall back to,
            // and quietly storing a weaker hash would be worse than stopping.
            throw new IllegalStateException("Cannot derive a " + ALGORITHM + " hash", cause);
        } finally {
            spec.clearPassword();
        }
    }

    /** Convenience for the CSV case, where the salt is already Base64 text. */
    public static String hash(char[] password, String saltBase64) {
        return hash(password, DECODER.decode(saltBase64));
    }

    /**
     * Checks a login attempt against the stored pair.
     *
     * <p>The comparison uses {@code MessageDigest.isEqual}, which does not stop at the first
     * differing byte. A plain {@code equals} would leak, through its timing, how much of the
     * hash a guess got right.
     *
     * <p>Corrupt stored material returns {@code false} instead of throwing: a hand-edited
     * row must fail that one login, not crash the login screen (R4).
     *
     * @return true only for the password the hash was made from
     */
    public static boolean verify(char[] attempt, String saltBase64, String hashBase64) {
        if (attempt == null || saltBase64 == null || hashBase64 == null) {
            return false;
        }
        try {
            byte[] salt = DECODER.decode(saltBase64);
            byte[] expected = DECODER.decode(hashBase64);
            byte[] actual = DECODER.decode(hash(attempt, salt));
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException corruptOrEmpty) {
            return false;
        }
    }
}
