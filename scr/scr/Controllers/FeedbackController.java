package scr.Controllers;

import scr.View.DBConnection;
import scr.View.ProvideFeedback;
import scr.View.ProvideFeedback.Assignment;
import scr.View.ProvideFeedback.Course;
import scr.View.ProvideFeedback.Submission;

import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import java.sql.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;

public class FeedbackController {

    // ---------- Tables given in the project schema ----------
    // feedback(feedback_id, comments, teacher_id, student_id, assignment_id, marks)
    // student_submit_assignment(student_id, assignment_id, file_path, submission_path)
    // assignment(assignment_id, title, due_date, course_id)

    // ---------- Assumed tables: change these names if yours differ ----------
    private static final String COURSE_TABLE = "course";
    private static final String COURSE_ID_COL = "course_id";
    private static final String COURSE_NAME_COL = "course_title";
    private static final String COURSE_TEACHER_COL = "teacher_id";

    private static final String STUDENT_TABLE = "student";
    private static final String STUDENT_ID_COL = "student_id";
    private static final String STUDENT_NAME_COL = "student_name";

    private static final int MAX_COMMENT_LENGTH = 1000;

    private final ProvideFeedback view;
    private final String teacherId;

    // Captured user input
    private Course selectedCourse;
    private Assignment selectedAssignment;
    private Submission selectedSubmission;

    private String comments = "";
    private int marks = 0;

    private boolean busy = false;

    public FeedbackController(ProvideFeedback view, String teacherId) {
        this.view = view;
        this.teacherId = teacherId == null ? "" : teacherId.trim();
    }

    // ================= STARTUP =================

    public void init() {

        try {
            view.setCourses(loadCoursesForTeacher(teacherId));

        } catch (Exception ex) {
            view.showError("Database Error",
                    "Could not load courses: " + describe(ex));
        }

        captureInput();
        refreshControls();

        view.setStatus("Step 1: Select a course.");
    }

    // ================= INPUT CAPTURE =================

    public void captureInput() {

        selectedCourse = view.getSelectedCourse();
        selectedAssignment = view.getSelectedAssignment();
        selectedSubmission = view.getSelectedSubmission();

        comments = view.getCommentsInput();
        marks = view.getMarksInput();
    }

    // ================= GETTERS =================

    public String getTeacherId() {
        return teacherId;
    }

    public Course getSelectedCourse() {
        return selectedCourse;
    }

    public Assignment getSelectedAssignment() {
        return selectedAssignment;
    }

    public Submission getSelectedSubmission() {
        return selectedSubmission;
    }

    public String getComments() {
        return comments;
    }

    public int getMarks() {
        return marks;
    }

    // ================= COURSE SELECTION =================

    public void onCourseChanged() {

        selectedCourse = view.getSelectedCourse();

        selectedAssignment = null;
        selectedSubmission = null;

        view.resetAssignment();

        captureInput();
        refreshControls();

        if (selectedCourse == null) {
            view.setStatus("Step 1: Select a course.");
            return;
        }

        try {
            view.setAssignments(loadAssignmentsForCourse(selectedCourse.getId()));
            view.setStatus("Step 2: Select an assignment.");

        } catch (Exception ex) {
            view.showError("Database Error",
                    "Could not load assignments: " + describe(ex));
        }

        refreshControls();
    }

    // ================= ASSIGNMENT SELECTION =================

    public void onAssignmentChanged() {

        captureInput();

        selectedSubmission = null;

        if (selectedAssignment == null) {
            view.showSubmissions(Collections.emptyList());
            view.setStatus("Step 2: Select an assignment.");
            refreshControls();
            return;
        }

        try {
            List<Submission> submissions = loadSubmissions(selectedAssignment.getId());

            view.showSubmissions(submissions);

            if (submissions.isEmpty()) {
                view.setStatus("No students have submitted this assignment yet.");
            } else {
                view.setStatus("Step 3: Select a student's submission.");
            }

        } catch (Exception ex) {

            view.showError("Submission Error",
                    "Could not load submissions: " + describe(ex));

            view.showSubmissions(Collections.emptyList());
        }

        captureInput();
        refreshControls();
    }

    // ================= SUBMISSION SELECTION =================

    public void onSubmissionSelected() {

        captureInput();

        if (selectedSubmission == null) {
            refreshControls();
            return;
        }

        view.showSubmissionDetails(selectedSubmission);

        // Load previously saved feedback, if any
        try {
            loadPreviousFeedback(selectedSubmission);

        } catch (Exception ex) {
            view.showError("Feedback Error",
                    "Could not load previous feedback: " + describe(ex));
        }

        captureInput();
        refreshControls();

        view.setStatus("Step 4: Enter comments and assign marks.");
    }

    // ================= PREVIOUS ASSIGNMENTS =================

    public void showPreviousAssignments() {

        captureInput();

        if (selectedCourse == null) {
            view.showMessage("Please select a course first.");
            return;
        }

        try {
            List<Assignment> assignments = loadAssignmentsForCourse(selectedCourse.getId());

            view.setAssignments(assignments);
            view.showSubmissions(Collections.emptyList());

            selectedAssignment = null;
            selectedSubmission = null;

            captureInput();
            refreshControls();

            view.setStatus("Select an assignment to review its submissions.");

        } catch (Exception ex) {
            view.showError("Database Error",
                    "Could not load previous assignments: " + describe(ex));
        }
    }

    // ================= CLEAR FEEDBACK =================

    public void clearFeedback() {

        if (selectedSubmission == null) {
            view.showMessage("Please select a submission first.");
            return;
        }

        view.clearFeedbackFields();

        captureInput();

        view.setStatus("Feedback fields cleared.");
    }

    // ================= SUBMIT FEEDBACK =================

    public void submitFeedback() {

        if (busy) return;

        captureInput();

        if (!validateFeedback()) return;

        final Submission submission = selectedSubmission;
        final String commentText = comments;
        final int markValue = marks;

        busy = true;
        refreshControls();

        view.setStatus("Saving feedback...");

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {

                saveFeedback(
                        submission.getStudentId(),
                        submission.getAssignmentId(),
                        teacherId,
                        commentText,
                        markValue
                );

                return null;
            }

            @Override
            protected void done() {

                busy = false;

                try {
                    get();

                    view.showMessage(
                            "Feedback submitted successfully.\n"
                            + "The student can now view the feedback."
                    );

                    view.setStatus("Feedback submitted successfully.");

                } catch (ExecutionException ex) {

                    view.showError("Save Error",
                            "Could not save feedback: " + describe(rootCause(ex)));

                    view.setStatus("Feedback could not be saved.");

                } catch (InterruptedException ex) {

                    Thread.currentThread().interrupt();

                    view.showError("Error", "The operation was interrupted.");
                }

                refreshControls();
            }

        }.execute();
    }

    // ================= VALIDATION =================

    private boolean validateFeedback() {

        if (teacherId.isEmpty()) {
            view.showMessage("Teacher ID is missing. Please log in again.");
            return false;
        }

        if (selectedCourse == null) {
            view.showMessage("Please select a course.");
            return false;
        }

        if (selectedAssignment == null) {
            view.showMessage("Please select an assignment.");
            return false;
        }

        if (selectedSubmission == null) {
            view.showMessage("Please select a student's submission.");
            return false;
        }

        if (marks < 0 || marks > 100) {
            view.showMessage("Marks must be a whole number between 0 and 100.");
            return false;
        }

        if (comments.length() > MAX_COMMENT_LENGTH) {
            view.showMessage("Comments must not exceed " + MAX_COMMENT_LENGTH
                    + " characters (currently " + comments.length() + ").");
            return false;
        }

        // Alternative flow: teacher may give comments, marks, or both.
        // If neither is given, confirm before saving empty feedback.
        if (comments.isEmpty() && marks == 0) {

            int choice = JOptionPane.showConfirmDialog(
                    view,
                    "You have not entered comments or marks.\n"
                    + "Do you want to submit empty feedback?",
                    "Confirm Feedback",
                    JOptionPane.YES_NO_OPTION
            );

            return choice == JOptionPane.YES_OPTION;
        }

        return true;
    }

    // ================= DATABASE CONNECTION =================

    // The Connection is NOT closed by callers: DBConnection normally returns a
    // shared connection and closing it would break every later query.
    private Connection getConnection() throws SQLException {

        Connection con = DBConnection.getConnection();

        if (con == null || con.isClosed()) {
            throw new SQLException("Database connection failed.");
        }

        return con;
    }

    // ================= DATABASE QUERIES =================

    /** Courses taught by this teacher. */
    private List<Course> loadCoursesForTeacher(String teacherId) throws SQLException {

        List<Course> courses = new ArrayList<>();

        String sql =
                "SELECT " + COURSE_ID_COL + ", " + COURSE_NAME_COL
                + " FROM " + COURSE_TABLE
                + " WHERE " + COURSE_TEACHER_COL + " = ?"
                + " ORDER BY " + COURSE_ID_COL;

        Connection con = getConnection();

        try (PreparedStatement pst = con.prepareStatement(sql)) {

            pst.setString(1, teacherId);

            try (ResultSet rs = pst.executeQuery()) {

                while (rs.next()) {
                    courses.add(new Course(
                            rs.getString(COURSE_ID_COL),
                            rs.getString(COURSE_NAME_COL)
                    ));
                }
            }
        }

        return courses;
    }

    /** Assignments of the selected course: assignment(assignment_id, title, due_date, course_id). */
    private List<Assignment> loadAssignmentsForCourse(String courseId) throws SQLException {

        List<Assignment> assignments = new ArrayList<>();

        String sql =
                "SELECT assignment_id, title "
                + "FROM assignment "
                + "WHERE course_id = ? "
                + "ORDER BY assignment_id DESC";

        Connection con = getConnection();

        try (PreparedStatement pst = con.prepareStatement(sql)) {

            pst.setString(1, courseId);

            try (ResultSet rs = pst.executeQuery()) {

                while (rs.next()) {
                    assignments.add(new Assignment(
                            rs.getInt("assignment_id"),
                            courseId,
                            rs.getString("title")
                    ));
                }
            }
        }

        return assignments;
    }

    /**
     * Students who submitted the assignment, from
     * student_submit_assignment(student_id, assignment_id, file_path, submission_path).
     * Names come from the student table; if that lookup is not possible the
     * student ID is shown instead, so the screen still works.
     */
    private List<Submission> loadSubmissions(int assignmentId) throws SQLException {

        String withNames =
                "SELECT s.student_id, s.file_path, s.submission_path, st."
                + STUDENT_NAME_COL + " AS student_name "
                + "FROM student_submit_assignment s "
                + "LEFT JOIN " + STUDENT_TABLE + " st ON s.student_id = st." + STUDENT_ID_COL + " "
                + "WHERE s.assignment_id = ? "
                + "ORDER BY s.student_id";

        String withoutNames =
                "SELECT s.student_id, s.file_path, s.submission_path, "
                + "NULL AS student_name "
                + "FROM student_submit_assignment s "
                + "WHERE s.assignment_id = ? "
                + "ORDER BY s.student_id";

        try {
            return runSubmissionQuery(withNames, assignmentId);

        } catch (SQLException nameLookupFailed) {
            // student table/columns differ from the assumed ones: fall back to IDs only
            return runSubmissionQuery(withoutNames, assignmentId);
        }
    }

    private List<Submission> runSubmissionQuery(String sql, int assignmentId)
            throws SQLException {

        List<Submission> submissions = new ArrayList<>();

        Connection con = getConnection();

        try (PreparedStatement pst = con.prepareStatement(sql)) {

            pst.setInt(1, assignmentId);

            try (ResultSet rs = pst.executeQuery()) {

                while (rs.next()) {

                    String studentId = rs.getString("student_id");
                    String name = rs.getString("student_name");

                    if (name == null || name.trim().isEmpty()) {
                        name = studentId;
                    }

                    submissions.add(new Submission(
                            assignmentId,
                            studentId,
                            name,
                            rs.getString("file_path"),
                            rs.getString("submission_path")
                    ));
                }
            }
        }

        return submissions;
    }

    /** Shows feedback already saved for this student + assignment (or clears the fields). */
    private void loadPreviousFeedback(Submission submission) throws SQLException {

        String sql =
                "SELECT comments, marks FROM feedback "
                + "WHERE student_id = ? AND assignment_id = ?";

        Connection con = getConnection();

        try (PreparedStatement pst = con.prepareStatement(sql)) {

            pst.setString(1, submission.getStudentId());
            pst.setInt(2, submission.getAssignmentId());

            try (ResultSet rs = pst.executeQuery()) {

                if (rs.next()) {

                    String savedComments = rs.getString("comments");
                    int savedMarks = rs.getInt("marks");

                    if (rs.wasNull()) {
                        savedMarks = 0;
                    }

                    view.setFeedback(savedComments, savedMarks);

                } else {
                    view.clearFeedbackFields();
                }
            }
        }
    }

    /**
     * Saves feedback for one student's submission.
     * feedback has no submission_id, so a row is identified by (student_id, assignment_id):
     * update it if it exists, otherwise insert a new one (feedback_id is auto-generated).
     */
    private void saveFeedback(String studentId,
                              int assignmentId,
                              String teacherId,
                              String comments,
                              int marks) throws SQLException {

        String checkSql =
                "SELECT feedback_id FROM feedback "
                + "WHERE student_id = ? AND assignment_id = ?";

        String insertSql =
                "INSERT INTO feedback "
                + "(comments, teacher_id, student_id, assignment_id, marks) "
                + "VALUES (?, ?, ?, ?, ?)";

        String updateSql =
                "UPDATE feedback SET comments = ?, teacher_id = ?, marks = ? "
                + "WHERE student_id = ? AND assignment_id = ?";

        Connection con = getConnection();

        boolean originalAutoCommit = con.getAutoCommit();

        con.setAutoCommit(false);

        try {

            boolean exists;

            try (PreparedStatement check = con.prepareStatement(checkSql)) {

                check.setString(1, studentId);
                check.setInt(2, assignmentId);

                try (ResultSet rs = check.executeQuery()) {
                    exists = rs.next();
                }
            }

            if (exists) {

                try (PreparedStatement update = con.prepareStatement(updateSql)) {

                    update.setString(1, comments);
                    update.setString(2, teacherId);
                    update.setInt(3, marks);
                    update.setString(4, studentId);
                    update.setInt(5, assignmentId);

                    update.executeUpdate();
                }

            } else {

                try (PreparedStatement insert = con.prepareStatement(insertSql)) {

                    insert.setString(1, comments);
                    insert.setString(2, teacherId);
                    insert.setString(3, studentId);
                    insert.setInt(4, assignmentId);
                    insert.setInt(5, marks);

                    insert.executeUpdate();
                }
            }

            con.commit();

        } catch (SQLException ex) {

            con.rollback();
            throw ex;

        } finally {
            con.setAutoCommit(originalAutoCommit);
        }
    }

    // ================= HELPERS =================

    private void refreshControls() {

        view.setControlStates(
                selectedCourse != null,
                selectedAssignment != null,
                selectedSubmission != null,
                busy
        );
    }

    private static Throwable rootCause(Throwable t) {

        Throwable cause = t;

        while (cause != null && cause.getCause() != null) {
            cause = cause.getCause();
        }

        return cause;
    }

    private static String describe(Throwable t) {

        if (t == null) return "Unknown error";

        return t.getMessage() != null
                ? t.getMessage()
                : t.getClass().getSimpleName();
    }
}