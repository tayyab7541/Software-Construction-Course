package scr.Controllers;

import scr.Model_classes.User_Login;
import scr.Model_classes.User_Login.AssignmentDeadline;
import scr.Model_classes.User_Login.Role;
import scr.View.AcademicRecords;
import scr.View.LoginScreen;
import scr.View.ManageCourses;
import scr.View.Manage_student;
import scr.View.ManageTeachers;
import scr.View.ProvideFeedback;
import scr.View.TeacherUploads;
import scr.View.UploadAssignment;

import javax.swing.JFrame;
import javax.swing.JButton;
import javax.swing.JPasswordField;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * CONTROLLER layer for the login screen and the role dashboard that follows it.
 * Flow: LoginScreen (view) -> this controller -> User_Login (model) -> database.
 */
public class LoginController {

    private final LoginScreen view;
    private final User_Login model = new User_Login();
    private final List<JFrame> openScreens = new ArrayList<>();

    private Role selectedRole;      // role chosen on the first page (null when not on the login form)
    private boolean busy = false;   // true while a login check is running
    private boolean checkingAdminSecretCode = false;

    private UserSession session;

    public LoginController(LoginScreen view) {
        this.view = view;
    }

    // ===================== LOGIN EVENTS FROM THE VIEW =====================

    /** One of the three "Login as ..." buttons was pressed. */
    public void selectRole(Role role) {
        selectedRole = role;
        view.showLoginForm(role);
    }

    /** "Back" button: return to the three role buttons. */
    public void back() {
        if (busy) {
            view.showMessage("Please wait for the login check to finish.");
            return;
        }
        if (session != null) {
            logout();
            return;
        }
        if (selectedRole == null) {
            view.showMessage("You are already at the start screen.");
            return;
        }
        selectedRole = null;
        view.showRoleButtons();
    }

    /** "Login" button (or Enter key). */
    public void login() {
        if (busy || selectedRole == null) return;

        final Role role = selectedRole;
        final String id = view.getIdInput();
        final char[] password = view.getPasswordInput();

        if (id.isEmpty() || password.length == 0) {
            Arrays.fill(password, '\0');
            view.showMessage("Please enter both your ID and your password.");
            return;
        }
        view.clearPassword();

        busy = true;
        view.setBusy(true);
        view.setStatus("Checking...");

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                try {
                    return model.authenticate(role, id, password);   // controller -> model -> database
                } finally {
                    Arrays.fill(password, '\0');
                }
            }

            @Override
            protected void done() {   // runs on the screen thread
                busy = false;
                view.setBusy(false);
                try {
                    String name = get();
                    if (name == null) {
                        view.clearPassword();
                        view.setStatus("Login failed.");
                        view.showError("Login Failed", "Incorrect " + role.getLabel() + " ID or password.");
                    } else {
                        openDashboard(role, id, name);
                    }
                } catch (ExecutionException ex) {
                    view.setStatus("Could not log in.");
                    view.showError("Database Error",
                            "Could not verify your login: " + describe(rootCause(ex)));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    // ===================== AFTER A SUCCESSFUL LOGIN =====================

    /** Shows the dashboard page with only the screens this role may use. */
    private void openDashboard(Role role, String id, String name) {
        session = new UserSession(role, id, name);
        selectedRole = null;                       // the login form is no longer active

        view.showDashboard(role, id, name);

        if (role == Role.STUDENT) {
            loadDeadlines();
        }
    }

    /** "Logout" button: forget the user and return to the three role buttons. */
    public void logout() {
        if (session != null) {
            session.invalidate();
        }
        session = null;
        selectedRole = null;
        for (JFrame screen : new ArrayList<>(openScreens)) {
            screen.dispose();
        }
        openScreens.clear();
        view.showDeadlines(Collections.emptyList());
        view.showRoleButtons();
    }

    // ===================== STUDENT: UPCOMING ASSIGNMENTS =====================

    /** Loads the student's upcoming assignments in the background and shows them. */
    public void loadDeadlines() {
        if (!requireRole(Role.STUDENT)) return;

        final String studentId = session.getUserId();
        final UserSession requestSession = session;
        view.setDeadlineStatus("Loading upcoming assignments...");

        new SwingWorker<List<AssignmentDeadline>, Void>() {
            @Override
            protected List<AssignmentDeadline> doInBackground() throws Exception {
                return model.loadUpcomingAssignments(studentId);   // controller -> model -> database
            }

            @Override
            protected void done() {
                if (session != requestSession) return;
                try {
                    List<AssignmentDeadline> list = get();
                    view.showDeadlines(list);
                    view.setDeadlineStatus(list.isEmpty()
                        ? "No upcoming assignments."
                        : list.size() + " upcoming assignment(s), earliest deadline first.");
                } catch (ExecutionException ex) {
                    view.showDeadlines(Collections.emptyList());
                    view.setDeadlineStatus("Could not load assignments.");
                    view.showError("Database Error",
                        "Could not load the upcoming assignments: " + describe(rootCause(ex)));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    /** "Submit Assignment": the course comes from the assignment selected in the list. */
    public void openSubmitAssignment() {
        if (!requireRole(Role.STUDENT)) return;
        AssignmentDeadline selected = view.getSelectedDeadline();
        if (selected == null) {
            view.showError("Select an Assignment",
                "Please select an assignment from the \"Upcoming Assignments\" list first.");
            return;
        }
        show(new UploadAssignment(session, selected.getCourseId()));
    }

    // ===================== OPENING THE OTHER SCREENS =====================
    // The logged-in user's id is passed in, so nobody types an id by hand.

    public void openAcademicRecords() {
        if (requireRole(Role.STUDENT)) show(new AcademicRecords(session));
    }

    public void openProvideFeedback() {
        if (requireRole(Role.TEACHER)) show(new ProvideFeedback(session));
    }

    public void openUploadCourseMaterial() {
        if (requireRole(Role.TEACHER)) show(new TeacherUploads(session));
    }

    public void openManageStudents() {
        verifyAdminSecretCode(() -> show(new Manage_student(session)));
    }

    public void openManageCourses() {
        verifyAdminSecretCode(() -> show(new ManageCourses(session)));
    }

    public void openManageTeachers() {
        verifyAdminSecretCode(() -> show(new ManageTeachers(session)));
    }

    private void verifyAdminSecretCode(Runnable onVerified) {
        if (!requireRole(Role.ADMIN) || checkingAdminSecretCode) return;

        JPasswordField codeField = new JPasswordField(20);
        int choice = JOptionPane.showConfirmDialog(view,
                new Object[]{"Enter the administrator secret code:", codeField},
                "Administrator Verification",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        char[] secretCode = codeField.getPassword();
        codeField.setText("");
        if (choice != JOptionPane.OK_OPTION) {
            Arrays.fill(secretCode, '\0');
            return;
        }
        if (secretCode.length == 0) {
            Arrays.fill(secretCode, '\0');
            view.showMessage("Enter the administrator secret code to continue.");
            return;
        }

        UserSession requestSession = session;
        checkingAdminSecretCode = true;
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                try {
                    return model.verifyAdminSecretCode(requestSession.getUserId(), secretCode);
                } finally {
                    Arrays.fill(secretCode, '\0');
                }
            }

            @Override
            protected void done() {
                checkingAdminSecretCode = false;
                if (session != requestSession || !requestSession.hasRole(Role.ADMIN)) return;
                try {
                    if (get()) {
                        onVerified.run();
                    } else {
                        view.showError("Access Denied", "The administrator secret code is incorrect.");
                    }
                } catch (ExecutionException ex) {
                    view.showError("Verification Error",
                            "Could not verify the administrator secret code: "
                                    + describe(rootCause(ex)));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void show(JFrame screen) {
        screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        Container screenContent = screen.getContentPane();
        JPanel screenLayout = new JPanel(new BorderLayout());
        screenLayout.add(screenContent, BorderLayout.CENTER);

        JPanel navigation = new JPanel(new BorderLayout());
        navigation.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 10, 8, 10));
        JButton backButton = new JButton("Back");
        backButton.addActionListener(e -> screen.dispose());
        navigation.add(backButton, BorderLayout.WEST);
        screenLayout.add(navigation, BorderLayout.SOUTH);
        screen.setContentPane(screenLayout);
        screen.setLocationRelativeTo(view);
        screen.revalidate();

        openScreens.add(screen);
        screen.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                openScreens.remove(screen);
            }
        });
    }

    private boolean requireRole(Role expected) {
        if (session != null && session.hasRole(expected)) {
            return true;
        }
        view.showError("Access Denied", "This action is not available for your signed-in role.");
        return false;
    }

    // ===================== HELPERS =====================

    private static Throwable rootCause(Throwable t) {
        Throwable cause = t;
        while (cause != null && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    private static String describe(Throwable t) {
        if (t == null) return "unknown error";
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }
}