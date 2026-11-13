package optima.service;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** GRASP Pure Fabrication: keeps hashing and password policy out of the entity classes. */
public class PasswordService {
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "@#$%&*";
    private static final int ITERATIONS = 65_536;
    private static final int KEY_BITS = 256;

    private int minLength = 8;
    private final SecureRandom random = new SecureRandom();

    public String generateTemporaryPassword() {
        StringBuilder b = new StringBuilder();
        b.append(pick(UPPER)).append(pick(LOWER)).append(pick(DIGITS)).append(pick(SYMBOLS));
        String all = UPPER + LOWER + DIGITS;
        while (b.length() < minLength + 2) {
            b.append(pick(all));
        }
        // shuffle so the character classes are not in a fixed position
        for (int i = b.length() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char c = b.charAt(i);
            b.setCharAt(i, b.charAt(j));
            b.setCharAt(j, c);
        }
        return b.toString();
    }

    private char pick(String from) {
        return from.charAt(random.nextInt(from.length()));
    }

    public String newSalt() {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** PBKDF2-HMAC-SHA256 of the password with the given Base64 salt. */
    public String hash(String plain, String salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(plain.toCharArray(), Base64.getDecoder().decode(salt), ITERATIONS, KEY_BITS);
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(key);
        } catch (Exception e) {
            throw new IllegalStateException("Password hashing is not available: " + e.getMessage(), e);
        }
    }

    public boolean matches(String plain, String hash, String salt) {
        if (plain == null || hash == null || salt == null) {
            return false;
        }
        return MessageDigest.isEqual(hash(plain, salt).getBytes(), hash.getBytes());
    }

    /** Policy: minimum length with at least one letter and one digit. */
    public boolean meetsPolicy(String plain) {
        return plain != null && plain.length() >= minLength && plain.chars().anyMatch(Character::isLetter)
                && plain.chars().anyMatch(Character::isDigit);
    }

    public int getMinLength() {
        return minLength;
    }
}
