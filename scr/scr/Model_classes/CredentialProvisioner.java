package scr.Model_classes;

import scr.Model_classes.User_Login.Role;

import java.io.Console;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;

/**
 * Operator utility for setting or resetting an account password without
 * accepting a password on the command line.
 */
public final class CredentialProvisioner {

    private CredentialProvisioner() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException(
                    "Usage: CredentialProvisioner <STUDENT|TEACHER|ADMIN> <user-id>");
        }

        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Run this command from a terminal that supports hidden input.");
        }

        Role role = Role.valueOf(args[0].toUpperCase(Locale.ROOT));
        String userId = args[1].trim();
        char[] password = console.readPassword("New password (12-128 characters): ");
        char[] confirmation = console.readPassword("Confirm password: ");
        try {
            if (password == null || confirmation == null || !Arrays.equals(password, confirmation)) {
                throw new IOException("Passwords do not match.");
            }
            new User_Login().setPassword(role, userId, password);
            console.printf("Password credential saved for %s account %s.%n", role, userId);
        } finally {
            if (password != null) Arrays.fill(password, '\0');
            if (confirmation != null) Arrays.fill(confirmation, '\0');
        }
    }
}
