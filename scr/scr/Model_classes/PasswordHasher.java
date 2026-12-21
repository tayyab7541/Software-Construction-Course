package scr.Model_classes;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

/** PBKDF2-HMAC-SHA-256 password hashing for account credentials. */
public final class PasswordHasher {

    public static final int SALT_LENGTH_BYTES = 16;
    public static final int HASH_LENGTH_BYTES = 32;
    public static final int ITERATIONS = 600_000;
    public static final int MIN_PASSWORD_LENGTH = 12;
    public static final int MAX_PASSWORD_LENGTH = 128;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    public static EncodedPassword hash(char[] password) throws GeneralSecurityException {
        if (password == null || password.length < MIN_PASSWORD_LENGTH
                || password.length > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password length must be between "
                    + MIN_PASSWORD_LENGTH + " and " + MAX_PASSWORD_LENGTH + " characters.");
        }

        byte[] salt = new byte[SALT_LENGTH_BYTES];
        RANDOM.nextBytes(salt);
        byte[] derived = derive(password, salt, ITERATIONS);
        return new EncodedPassword(salt, derived, ITERATIONS);
    }

    public static boolean verify(char[] password, byte[] salt, byte[] expectedHash, int iterations)
            throws GeneralSecurityException {
        if (password == null || password.length > MAX_PASSWORD_LENGTH
                || salt == null || salt.length != SALT_LENGTH_BYTES
                || expectedHash == null || expectedHash.length != HASH_LENGTH_BYTES
                || iterations != ITERATIONS) {
            return false;
        }

        byte[] actualHash = derive(password, salt, iterations);
        try {
            return MessageDigest.isEqual(expectedHash, actualHash);
        } finally {
            Arrays.fill(actualHash, (byte) 0);
        }
    }

    private static byte[] derive(char[] password, byte[] salt, int iterations)
            throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_LENGTH_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    public static final class EncodedPassword {
        private final byte[] salt;
        private final byte[] hash;
        private final int iterations;

        private EncodedPassword(byte[] salt, byte[] hash, int iterations) {
            this.salt = salt.clone();
            this.hash = hash.clone();
            this.iterations = iterations;
            Arrays.fill(hash, (byte) 0);
        }

        public byte[] getSalt() {
            return salt.clone();
        }

        public byte[] getHash() {
            return hash.clone();
        }

        public int getIterations() {
            return iterations;
        }
    }
}
