package scr.View;

/** Compatibility entry point that always starts at the authenticated login screen. */
public final class MainDashboard {

    private MainDashboard() {
    }

    public static void main(String[] args) {
        LoginScreen.main(args);
    }
}
