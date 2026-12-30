package store;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;
import java.security.*;
import java.util.*;

final class Passwords {
    private static final String FORMAT = "$argon2id$v=19$m=19456,t=2,p=1$";
    private static final SecureRandom RANDOM = new SecureRandom();

    static String hash(char[] password) {
        if (password.length < 10 || password.length > 128 || java.nio.CharBuffer.wrap(password).chars().allMatch(Character::isWhitespace))
            throw new IllegalArgumentException("Choose a password with 10 to 128 characters.");
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        var encoder = Base64.getEncoder().withoutPadding();
        return FORMAT + encoder.encodeToString(salt) + "$" + encoder.encodeToString(derive(password, salt));
    }

    static boolean matches(char[] password, String stored) {
        if (!stored.startsWith(FORMAT) || password.length > 128) return false;
        String[] fields = stored.substring(FORMAT.length()).split("[$]");
        var decoder = Base64.getDecoder();
        return fields.length == 2 && MessageDigest.isEqual(decoder.decode(fields[1]),
                derive(password, decoder.decode(fields[0])));
    }

    private static byte[] derive(char[] password, byte[] salt) {
        var generator = new Argon2BytesGenerator();
        generator.init(new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withMemoryAsKB(19456).withIterations(2).withParallelism(1).withSalt(salt).build());
        byte[] key = new byte[32];
        generator.generateBytes(password, key);
        return key;
    }
}
