
package scr.Controllers;

import javax.swing.*;

import scr.View.AssignmentItem;
import scr.View.UploadAssignment;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class UploadAssignmentController {

    UploadAssignment view;

    String studentId;
    String courseId;

    File selectedFile;
    AssignmentItem selectedAssignment;

    boolean busy = false;

    public UploadAssignmentController(UploadAssignment view,
                                      String studentId,
                                      String courseId) {

        this.view = view;
        this.studentId = studentId;
        this.courseId = courseId;
    }

    // ===================== INITIALIZATION =====================

    public void init() {
        loadAssignments();
    }

    // ===================== LOAD ASSIGNMENTS =====================

    public void loadAssignments() {

        if (busy) return;
        busy = true;

        SwingWorker<List<AssignmentItem>, Void> worker =
                new SwingWorker<List<AssignmentItem>, Void>() {

            @Override
            protected List<AssignmentItem> doInBackground()
                    throws Exception {
                return fetchAssignments();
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
                                "No assignments are available."
                        );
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

    // ===================== ASSIGNMENT DETAILS =====================

    public void loadAssignmentDetails() {

        selectedAssignment =
                (AssignmentItem) view.getAssignmentBox().getSelectedItem();

        selectedFile = null;
        view.clearFile();

        if (selectedAssignment == null) return;

        view.getInstructionsArea().setText(
                selectedAssignment.instructions
        );

        view.getDeadlineField().setText(
                selectedAssignment.deadline.toString()
        );

        view.getAllowedTypesField().setText(
                selectedAssignment.allowedTypes
        );

        checkExistingSubmission();
    }

    // ===================== CHECK EXISTING SUBMISSION =====================

    private void checkExistingSubmission() {

        try (Connection con = getConnection()) {

            String sql = "SELECT status, submitted_at FROM " +
                    "assignment_submissions " +
                    "WHERE assignment_id = ? AND student_id = ?";

            try (PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setInt(1, selectedAssignment.assignmentId);
                ps.setString(2, studentId);

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {

                        view.getStatusLabel().setText(
                                "Already submitted: " +
                                rs.getString("status") +
                                " at " + rs.getTimestamp("submitted_at")
                        );

                    } else {
                        view.getStatusLabel().setText(
                                "Not submitted yet."
                        );
                    }
                }
            }

        } catch (SQLException e) {
            view.getStatusLabel().setText(
                    "Could not check submission status."
            );
        }
    }

    // ===================== CHOOSE FILE =====================

    public void chooseFile() {

        selectedAssignment =
                (AssignmentItem) view.getAssignmentBox().getSelectedItem();

        if (selectedAssignment == null) {
            JOptionPane.showMessageDialog(view,
                    "Please select an assignment first.");
            return;
        }

        if (isDeadlinePassed() && !selectedAssignment.allowLate) {
            JOptionPane.showMessageDialog(view,
                    "The deadline has passed. Upload is disabled.");
            return;
        }

        JFileChooser chooser = new JFileChooser();

        int result = chooser.showOpenDialog(view);

        if (result == JFileChooser.APPROVE_OPTION) {

            selectedFile = chooser.getSelectedFile();

            if (validateFile()) {
                view.getFileField().setText(
                        selectedFile.getAbsolutePath()
                );
            } else {
                selectedFile = null;
                view.clearFile();
            }
        }
    }

    // ===================== FILE VALIDATION =====================

    private boolean validateFile() {

        if (selectedFile == null || !selectedFile.exists()) {
            JOptionPane.showMessageDialog(view,
                    "Please select a valid file.");
            return false;
        }

        double fileSizeMB =
                selectedFile.length() / (1024.0 * 1024.0);

        if (fileSizeMB > selectedAssignment.maxFileSizeMB) {
            JOptionPane.showMessageDialog(view,
                    "File size exceeds the allowed limit of " +
                    selectedAssignment.maxFileSizeMB + " MB.");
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
                selectedAssignment.allowedTypes.toLowerCase().split(",");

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

    // ===================== SUBMIT ASSIGNMENT =====================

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

        if (isDeadlinePassed() && !selectedAssignment.allowLate) {
            JOptionPane.showMessageDialog(view,
                    "Deadline has passed. Submission is disabled.");
            return;
        }

        busy = true;

        final File fileToUpload = selectedFile;
        final String comment = view.getCommentArea().getText().trim();

        SwingWorker<Boolean, Void> worker =
                new SwingWorker<Boolean, Void>() {

            @Override
            protected Boolean doInBackground() throws Exception {

                if (hasSubmission()) {
                    throw new SQLException(
                            "Assignment has already been submitted. Use Replace File."
                    );
                }

                return saveSubmission(fileToUpload, comment);
            }

            @Override
            protected void done() {
                try {
                    if (get()) {

                        JOptionPane.showMessageDialog(view,
                                "Submitted successfully.");

                        view.getStatusLabel().setText(
                                "Submitted at " +
                                new Timestamp(System.currentTimeMillis())
                        );

                        selectedFile = null;
                        view.clearFile();
                        view.getCommentArea().setText("");
                    }

                } catch (Exception e) {
                    JOptionPane.showMessageDialog(view,
                            "Assignment could not be submitted. Please try again.");
                } finally {
                    busy = false;
                    checkExistingSubmission();
                }
            }
        };

        worker.execute();
    }

    // ===================== REPLACE SUBMITTED FILE =====================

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

        SwingWorker<Boolean, Void> worker =
                new SwingWorker<Boolean, Void>() {

            @Override
            protected Boolean doInBackground() throws Exception {

                if (!hasSubmission()) {
                    throw new SQLException(
                            "No previous submission exists to replace."
                    );
                }

                return updateSubmission(fileToUpload, comment);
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
                            "File could not be replaced. Please try again.");
                } finally {
                    busy = false;
                    checkExistingSubmission();
                }
            }
        };

        worker.execute();
    }

    // ===================== DEADLINE CHECK =====================

    private boolean isDeadlinePassed() {

        return new Timestamp(System.currentTimeMillis())
                .after(selectedAssignment.deadline);
    }

    // ===================== CANCEL OPERATION =====================

    public void cancelOperation() {

        selectedFile = null;

        view.clearFile();
        view.getCommentArea().setText("");

        view.getStatusLabel().setText(
                "Submission cancelled. No file was saved."
        );
    }

    // ===================== BACK =====================

    public void goBack() {
        view.dispose();
    }

    // ===================== DATABASE / EXTERNAL HOOKS =====================

    private Connection getConnection() throws SQLException {

        return DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/your_database",
                "root",
                "your_password"
        );
    }

    private List<AssignmentItem> fetchAssignments() throws SQLException {

        List<AssignmentItem> assignments = new ArrayList<>();

        String sql = "SELECT assignment_id, title, instructions, " +
                "deadline, allowed_file_types, max_file_size_mb, allow_late " +
                "FROM assignments WHERE course_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, courseId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    assignments.add(new AssignmentItem(
                            rs.getInt("assignment_id"),
                            rs.getString("title"),
                            rs.getString("instructions"),
                            rs.getTimestamp("deadline"),
                            rs.getString("allowed_file_types"),
                            rs.getDouble("max_file_size_mb"),
                            rs.getBoolean("allow_late")
                    ));
                }
            }
        }

        return assignments;
    }

    private boolean hasSubmission() throws SQLException {

        String sql = "SELECT submission_id FROM assignment_submissions " +
                "WHERE assignment_id = ? AND student_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, selectedAssignment.assignmentId);
            ps.setString(2, studentId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean saveSubmission(File file, String comment)
            throws Exception {

        String folder = "uploads/assignments/";
        File directory = new File(folder);

        if (!directory.exists()) {
            directory.mkdirs();
        }

        String fileName = studentId + "_" +
                selectedAssignment.assignmentId + "_" +
                System.currentTimeMillis() + "_" +
                file.getName();

        File destination = new File(directory, fileName);

        Files.copy(file.toPath(), destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING);

        String status = isDeadlinePassed() ? "Late" : "Submitted";

        String sql = "INSERT INTO assignment_submissions " +
                "(assignment_id, student_id, file_path, comment, status, submitted_at) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, selectedAssignment.assignmentId);
            ps.setString(2, studentId);
            ps.setString(3, destination.getPath());
            ps.setString(4, comment);
            ps.setString(5, status);
            ps.setTimestamp(6,
                    new Timestamp(System.currentTimeMillis()));

            return ps.executeUpdate() > 0;
        }
    }

    private boolean updateSubmission(File file, String comment)
            throws Exception {

        String folder = "uploads/assignments/";
        File directory = new File(folder);

        if (!directory.exists()) {
            directory.mkdirs();
        }

        String fileName = studentId + "_" +
                selectedAssignment.assignmentId + "_" +
                System.currentTimeMillis() + "_" +
                file.getName();

        File destination = new File(directory, fileName);

        Files.copy(file.toPath(), destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING);

        String sql = "UPDATE assignment_submissions SET " +
                "file_path = ?, comment = ?, status = ?, submitted_at = ? " +
                "WHERE assignment_id = ? AND student_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, destination.getPath());
            ps.setString(2, comment);
            ps.setString(3, "Submitted");
            ps.setTimestamp(4,
                    new Timestamp(System.currentTimeMillis()));
            ps.setInt(5, selectedAssignment.assignmentId);
            ps.setString(6, studentId);

            return ps.executeUpdate() > 0;
        }
    }
}
