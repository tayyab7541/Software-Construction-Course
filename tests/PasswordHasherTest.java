import scr.Model_classes.PasswordHasher;

import java.security.GeneralSecurityException;
import java.util.Arrays;

public final class PasswordHasherTest {

    private PasswordHasherTest() {
    }

    public static void main(String[] args) throws GeneralSecurityException {
        char[] password = "correct horse battery staple".toCharArray();
        char[] wrongPassword = "incorrect horse battery staple".toCharArray();
        PasswordHasher.EncodedPassword first = PasswordHasher.hash(password);
        PasswordHasher.EncodedPassword second = PasswordHasher.hash(password);

        check(PasswordHasher.verify(password, first.getSalt(), first.getHash(), first.getIterations()),
                "the original password must verify");
        check(!PasswordHasher.verify(wrongPassword, first.getSalt(), first.getHash(), first.getIterations()),
                "a different password must not verify");
        check(!Arrays.equals(first.getSalt(), second.getSalt()), "each password hash must use a fresh salt");
        check(!PasswordHasher.verify(password, first.getSalt(), first.getHash(), first.getIterations() - 1),
                "unsupported iteration counts must be rejected");

        Arrays.fill(password, '\0');
        Arrays.fill(wrongPassword, '\0');
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
