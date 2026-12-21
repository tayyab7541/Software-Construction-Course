package scr.Controllers;

import scr.Model_classes.User_Login.Role;

/**
 * Authenticated identity established by LoginController after model verification.
 * The package-private constructor prevents views and entry points from fabricating
 * a session.
 */
public final class UserSession {

    private final Role role;
    private final String userId;
    private final String displayName;
    private volatile boolean active = true;

    UserSession(Role role, String userId, String displayName) {
        if (role == null || userId == null || userId.trim().isEmpty()
                || displayName == null || displayName.trim().isEmpty()) {
            throw new IllegalArgumentException("A session requires a role and authenticated user.");
        }
        this.role = role;
        this.userId = userId;
        this.displayName = displayName;
    }

    public Role getRole() {
        return role;
    }

    public String getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    boolean hasRole(Role expected) {
        return active && role == expected;
    }

    void invalidate() {
        active = false;
    }
}
