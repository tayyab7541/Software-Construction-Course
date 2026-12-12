package scr.Controllers;

import scr.Model_classes.User_Login;
import scr.Model_classes.User_Login.AssignmentDeadline;
import scr.Model_classes.User_Login.Role;
import scr.View.AcademicRecords;
import scr.View.LoginScreen;
import scr.View.ManageCourses;
import scr.View.Manage_student;
import scr.View.ProvideFeedback;
import scr.View.TeacherUploads;
import scr.View.UploadAssignment;

import javax.swing.JFrame;
import javax.swing.SwingWorker;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * CONTROLLER layer for the login screen and the role dashboard that follows it.
 * Flow: LoginScreen (view) -> this controller -> User_Login (model) -> database.
 */
public class LoginController {

    private final LoginScreen view;
    private final User_Login model = new User_Login();

    private Role selectedRole;      // role chosen on the first page (null when not on the login form)
    private boolean busy = false;   // true while a login check is running

    // The user who is logged in (set after a successful login, cleared on logout)
    private Role loggedRole;
    private String loggedId;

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
        if (busy) return;
        selectedRole = null;
        view.showRoleButtons();
    }

    /** "Login" button (or Enter key). */
    public void login() {
        if (busy || selectedRole == null) return;

        final Role role = selectedRole;
        final String id = view.getIdInput();
        final String password = view.getPasswordInput();

        if (id.isEmpty() || password.isEmpty()) {
            view.showMessage("Please enter both your ID and your password.");
            return;
        }

        busy = true;
        view.setBusy(true);
        view.setStatus("Checking...");

        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return model.authenticate(role, id, password);   // controller -> model -> database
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
                    view.showError("Database Error", "Could not check your login: " + describe(rootCause(ex)));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    // ===================== AFTER A SUCCESSFUL LOGIN =====================

    /** Shows the dashboard page with only the screens this role may use. */
    private void openDashboard(Role role, String id, String name) {
        loggedRole = role;
        loggedId = id;
        selectedRole = null;                       // the login form is no longer active

        view.showDashboard(role, id, name);

        if (role == Role.STUDENT) {
            loadDeadlines();
        }
    }

    /** "Logout" button: forget the user and return to the three role buttons. */
    public void logout() {
        loggedRole = null;
        loggedId = null;
        selectedRole = null;
        view.showDeadlines(Collections.emptyList());
        view.showRoleButtons();
    }

    // ===================== STUDENT: UPCOMING ASSIGNMENTS =====================

    /** Loads the student's upcoming assignments in the background and shows them. */
    public void loadDeadlines() {
        if (loggedRole != Role.STUDENT) return;

        final String studentId = loggedId;
        view.setDeadlineStatus("Loading upcoming assignments...");

        new SwingWorker<List<AssignmentDeadline>, Void>() {
            @Override
            protected List<AssignmentDeadline> doInBackground() throws Exception {
                return model.loadUpcomingAssignments(studentId);   // controller -> model -> database
            }

            @Override
            protected void done() {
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
        AssignmentDeadline selected = view.getSelectedDeadline();
        if (selected == null) {
            view.showError("Select an Assignment",
                "Please select an assignment from the \"Upcoming Assignments\" list first.");
            return;
        }
        show(new UploadAssignment(loggedId, selected.getCourseId()));
    }

    // ===================== OPENING THE OTHER SCREENS =====================
    // The logged-in user's id is passed in, so nobody types an id by hand.

    public void openAcademicRecords()      { show(new AcademicRecords(loggedId)); }   // student
    public void openProvideFeedback()      { show(new ProvideFeedback(loggedId)); }   // teacher
    public void openUploadCourseMaterial() { show(new TeacherUploads(loggedId)); }    // teacher
    public void openManageStudents()       { show(new Manage_student()); }            // admin
    public void openManageCourses()        { show(new ManageCourses()); }             // admin

    private void show(JFrame screen) {
        screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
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