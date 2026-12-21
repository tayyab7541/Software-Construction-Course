package scr.Controllers;

import scr.Model_classes.FeedbackModel;
import scr.Model_classes.FeedbackModel.Assignment;
import scr.Model_classes.FeedbackModel.Course;
import scr.Model_classes.FeedbackModel.Feedback;
import scr.Model_classes.FeedbackModel.Submission;
import scr.Model_classes.User_Login.Role;
import scr.View.ProvideFeedback;

import javax.swing.SwingWorker;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * CONTROLLER: reacts to View events, reads input from the View, asks the Model
 * to validate/load/save, and tells the View what to show. No SQL, no Swing widgets.
 */
public class FeedbackController {

    private final ProvideFeedback view;
    private final FeedbackModel model;
    private final String teacherId;

    private boolean busy = false;

    public FeedbackController(ProvideFeedback view, FeedbackModel model, UserSession session) {
        if (session == null || !session.hasRole(Role.TEACHER)) {
            throw new IllegalArgumentException("Faculty access is required.");
        }
        this.view = view;
        this.model = model;
        this.teacherId = session.getUserId();
    }

    // ================= STARTUP =================

    public void init() {
        try {
            view.setCourses(model.getCoursesForTeacher(teacherId));
        } catch (Exception ex) {
            view.showError("Database Error", "Could not load courses: " + describe(ex));
        }
        refreshControls();
        view.setStatus("Step 1: Select a course.");
    }

    // ================= SELECTION EVENTS =================

    public void onCourseChanged() {
        view.resetAssignment();

        Course course = view.getSelectedCourse();
        refreshControls();

        if (course == null) {
            view.setStatus("Step 1: Select a course.");
            return;
        }

        try {
            view.setAssignments(model.getAssignmentsForCourse(course.getId(), teacherId));
            view.setStatus("Step 2: Select an assignment.");
        } catch (Exception ex) {
            view.showError("Database Error", "Could not load assignments: " + describe(ex));
        }
        refreshControls();
    }

    public void onAssignmentChanged() {
        Assignment assignment = view.getSelectedAssignment();

        if (assignment == null) {
            view.showSubmissions(Collections.<Submission>emptyList());
            view.setStatus("Step 2: Select an assignment.");
            refreshControls();
            return;
        }

        try {
            List<Submission> submissions = model.getSubmissions(assignment.getId(), teacherId);
            view.showSubmissions(submissions);
            view.setStatus(submissions.isEmpty()
                    ? "No students have submitted this assignment yet."
                    : "Step 3: Select a student's submission.");
        } catch (Exception ex) {
            view.showError("Submission Error", "Could not load submissions: " + describe(ex));
            view.showSubmissions(Collections.<Submission>emptyList());
        }
        refreshControls();
    }

    public void onSubmissionSelected() {
        Submission submission = view.getSelectedSubmission();

        if (submission == null) {
            refreshControls();
            return;
        }

        view.showSubmissionDetails(submission);

        try {
            Feedback saved = model.findFeedback(teacherId, submission.getStudentId(),
                    submission.getAssignmentId());
            if (saved == null) {
                view.clearFeedbackFields();
            } else {
                view.setFeedback(saved.getComment(), saved.getMarks());
            }
        } catch (Exception ex) {
            view.showError("Feedback Error", "Could not load previous feedback: " + describe(ex));
        }

        refreshControls();
        view.setStatus("Step 4: Enter comments and assign marks.");
    }

    // ================= OTHER ACTIONS =================

    public void showPreviousAssignments() {
        Course course = view.getSelectedCourse();
        if (course == null) {
            view.showMessage("Please select a course first.");
            return;
        }
        try {
            view.setAssignments(model.getAssignmentsForCourse(course.getId(), teacherId));
            view.showSubmissions(Collections.<Submission>emptyList());
            refreshControls();
            view.setStatus("Select an assignment to review its submissions.");
        } catch (Exception ex) {
            view.showError("Database Error", "Could not load previous assignments: " + describe(ex));
        }
    }

    public void clearFeedback() {
        if (view.getSelectedSubmission() == null) {
            view.showMessage("Please select a submission first.");
            return;
        }
        view.clearFeedbackFields();
        view.setStatus("Feedback fields cleared.");
    }

    // ================= SUBMIT FEEDBACK =================

    public void submitFeedback() {
        if (busy) return;

        if (view.getSelectedCourse() == null) {
            view.showMessage("Please select a course.");
            return;
        }
        if (view.getSelectedAssignment() == null) {
            view.showMessage("Please select an assignment.");
            return;
        }
        Submission submission = view.getSelectedSubmission();
        if (submission == null) {
            view.showMessage("Please select a student's submission.");
            return;
        }

        // View input -> domain object
        final Feedback feedback = new Feedback(
                teacherId,
                submission.getStudentId(),
                submission.getAssignmentId(),
                view.getCommentsInput(),
                view.getMarksInput());

        // Domain rules live in the Model
        String error = feedback.validate();
        if (error != null) {
            view.showMessage(error);
            return;
        }

        if (feedback.isEmpty() && !view.confirmEmptyFeedback()) {
            return;
        }

        busy = true;
        refreshControls();
        view.setStatus("Saving feedback...");

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {
                model.saveFeedback(feedback);
                return null;
            }

            @Override
            protected void done() {
                busy = false;
                try {
                    get();
                    view.showMessage("Feedback submitted successfully.\n"
                            + "The student can now view the feedback.");
                    view.setStatus("Feedback submitted successfully.");
                } catch (ExecutionException ex) {
                    view.showError("Save Error", "Could not save feedback: " + describe(rootCause(ex)));
                    view.setStatus("Feedback could not be saved.");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    view.showError("Error", "The operation was interrupted.");
                }
                refreshControls();
            }
        }.execute();
    }

    // ================= HELPERS =================

    private void refreshControls() {
        view.setControlStates(
                view.getSelectedCourse() != null,
                view.getSelectedAssignment() != null,
                view.getSelectedSubmission() != null,
                busy);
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
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }
}