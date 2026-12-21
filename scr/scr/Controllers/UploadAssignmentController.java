package scr.Controllers;

import javax.swing.*;
import scr.View.AssignmentItem;
import scr.View.UploadAssignment;
import scr.Model_classes.UploadAssignmentModel;
import scr.Model_classes.User_Login.Role;
import java.io.File;
import java.sql.Timestamp;
import java.util.List;

public class UploadAssignmentController {

    private UploadAssignment view;
    private UploadAssignmentModel model;
    private String studentId;
    private String courseId;

    private File selectedFile;
    private AssignmentItem selectedAssignment;
    private boolean busy = false;

    public UploadAssignmentController(UploadAssignment view,
                                      UserSession session, String courseId) {
        if (session == null || !session.hasRole(Role.STUDENT)
                || courseId == null || courseId.trim().isEmpty()) {
            throw new IllegalArgumentException("Student access and a course are required.");
        }
        this.view = view;
        this.studentId = session.getUserId();
        this.courseId = courseId.trim();
        this.model = new UploadAssignmentModel();
    }

    public void init() {
        loadAssignments();
    }

    public void loadAssignments() {
        if (busy) return;
        busy = true;

        SwingWorker<List<AssignmentItem>, Void> worker =
                new SwingWorker<List<AssignmentItem>, Void>() {
            @Override
            protected List<AssignmentItem> doInBackground() throws Exception {
                return model.fetchAssignments(courseId, studentId);
            }

            @Override
            protected void done() {
                try {
                    List<AssignmentItem> assignments = get();
                    view.getAssignmentBox().removeAllItems();

                    for (AssignmentItem item : assignments) {
                        view.getAssignmentBox().addItem(item);
                    }

                    if (assignments.isEmpty()) {
                        view.getStatusLabel().setText(
                                "No assignments are available.");
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(view,
                            "Assignments could not be loaded.");
                } finally {
                    busy = false;
                }
            }
        };
        worker.execute();
    }

    public void loadAssignmentDetails() {
        selectedAssignment =
                (AssignmentItem) view.getAssignmentBox().getSelectedItem();

        selectedFile = null;
        view.clearFile();

        if (selectedAssignment == null) return;

        view.getInstructionsArea().setText(selectedAssignment.getInstructions());
        view.getDeadlineField().setText(selectedAssignment.getDeadline().toString());
        view.getAllowedTypesField().setText(selectedAssignment.getAllowedTypes());

        checkExistingSubmission();
    }

    private void checkExistingSubmission() {
        if (selectedAssignment == null) return;

        try {
            Object[] submission = model.getSubmission(
                    selectedAssignment.getAssignmentId(), studentId);

            if (submission != null) {
                view.getStatusLabel().setText(
                        "Already submitted: " + submission[0]
                        + " at " + submission[1]);
            } else {
                view.getStatusLabel().setText("Not submitted yet.");
            }
        } catch (Exception e) {
            view.getStatusLabel().setText(
                    "Could not check submission status.");
        }
    }

    public void chooseFile() {
        selectedAssignment =
                (AssignmentItem) view.getAssignmentBox().getSelectedItem();

        if (selectedAssignment == null) {
            JOptionPane.showMessageDialog(view,
                    "Please select an assignment first.");
            return;
        }

        if (isDeadlinePassed() && !selectedAssignment.isAllowLate()) {
            JOptionPane.showMessageDialog(view,
                    "The deadline has passed. Upload is disabled.");
            return;
        }

        JFileChooser chooser = new JFileChooser();
        int result = chooser.showOpenDialog(view);

        if (result == JFileChooser.APPROVE_OPTION) {
            selectedFile = chooser.getSelectedFile();

            if (validateFile()) {
                view.getFileField().setText(selectedFile.getAbsolutePath());
            } else {
                selectedFile = null;
                view.clearFile();
            }
        }
    }

    private boolean validateFile() {
        if (selectedFile == null || !selectedFile.exists()) {
            JOptionPane.showMessageDialog(view,
                    "Please select a valid file.");
            return false;
        }

        double fileSizeMB = selectedFile.length() / (1024.0 * 1024.0);
        if (fileSizeMB > selectedAssignment.getMaxFileSizeMB()) {
            JOptionPane.showMessageDialog(view,
                    "File size exceeds the allowed limit of "
                    + selectedAssignment.getMaxFileSizeMB() + " MB.");
            return false;
        }

        String fileName = selectedFile.getName();
        int dot = fileName.lastIndexOf(".");
        if (dot == -1) {
            JOptionPane.showMessageDialog(view,
                    "File must have an extension.");
            return false;
        }

        String extension = fileName.substring(dot + 1).toLowerCase();
        String[] allowed =
                selectedAssignment.getAllowedTypes().toLowerCase().split(",");

        boolean valid = false;
        for (String type : allowed) {
            if (extension.equals(type.trim().replace(".", ""))) {
                valid = true;
                break;
            }
        }

        if (!valid) {
            JOptionPane.showMessageDialog(view,
                    "This file type is not allowed.");
            return false;
        }
        return true;
    }

    public void submitAssignment() {
        if (busy) return;

        selectedAssignment =
                (AssignmentItem) view.getAssignmentBox().getSelectedItem();

        if (selectedAssignment == null) {
            JOptionPane.showMessageDialog(view,
                    "Please select an assignment.");
            return;
        }

        if (selectedFile == null || !validateFile()) {
            JOptionPane.showMessageDialog(view,
                    "Please choose a file before submitting.");
            return;
        }

        if (isDeadlinePassed() && !selectedAssignment.isAllowLate()) {
            JOptionPane.showMessageDialog(view,
                    "Deadline has passed. Submission is disabled.");
            return;
        }

        busy = true;
        final File fileToUpload = selectedFile;
        final String comment = view.getCommentArea().getText().trim();
        final int assignmentId = selectedAssignment.getAssignmentId();

        SwingWorker<Boolean, Void> worker =
                new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                if (model.hasSubmission(assignmentId, studentId)) {
                    throw new Exception(
                            "Assignment has already been submitted. Use Replace File.");
                }
                return model.saveSubmission(fileToUpload, comment, assignmentId, studentId);
            }

            @Override
            protected void done() {
                try {
                    if (get()) {
                        JOptionPane.showMessageDialog(view,
                                "Submitted successfully.");
                        view.getStatusLabel().setText(
                                "Submitted at " +
                                new Timestamp(System.currentTimeMillis()));
                        selectedFile = null;
                        view.clearFile();
                        view.getCommentArea().setText("");
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(view,
                            "Assignment could not be submitted: " + getErrorMessage(e));
                } finally {
                    busy = false;
                    checkExistingSubmission();
                }
            }
        };
        worker.execute();
    }

    public void replaceFile() {
        if (busy) return;

        selectedAssignment =
                (AssignmentItem) view.getAssignmentBox().getSelectedItem();

        if (selectedAssignment == null) {
            JOptionPane.showMessageDialog(view,
                    "Please select an assignment.");
            return;
        }

        if (isDeadlinePassed()) {
            JOptionPane.showMessageDialog(view,
                    "File can only be replaced before the deadline.");
            return;
        }

        if (selectedFile == null || !validateFile()) {
            JOptionPane.showMessageDialog(view,
                    "Please choose a file to replace the old one.");
            return;
        }

        busy = true;
        final File fileToUpload = selectedFile;
        final String comment = view.getCommentArea().getText().trim();
        final int assignmentId = selectedAssignment.getAssignmentId();

        SwingWorker<Boolean, Void> worker =
                new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                if (!model.hasSubmission(assignmentId, studentId)) {
                    throw new Exception(
                            "No previous submission exists to replace.");
                }
                return model.updateSubmission(fileToUpload, comment,
                        assignmentId, studentId);
            }

            @Override
            protected void done() {
                try {
                    if (get()) {
                        JOptionPane.showMessageDialog(view,
                                "Assignment file replaced successfully.");
                        selectedFile = null;
                        view.clearFile();
                        view.getCommentArea().setText("");
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(view,
                            "File could not be replaced: " + getErrorMessage(e));
                } finally {
                    busy = false;
                    checkExistingSubmission();
                }
            }
        };
        worker.execute();
    }

    private boolean isDeadlinePassed() {
        return new Timestamp(System.currentTimeMillis())
                .after(selectedAssignment.getDeadline());
    }

    public void cancelOperation() {
        selectedFile = null;
        view.clearFile();
        view.getCommentArea().setText("");
        view.getStatusLabel().setText(
                "Submission cancelled. No file was saved.");
    }

    public void goBack() {
        view.dispose();
    }

    private String getErrorMessage(Exception exception) {
        Throwable cause = exception;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
