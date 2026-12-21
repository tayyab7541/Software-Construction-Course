package scr.Model_classes;

import scr.Database.DBConnection;
import scr.View.AssignmentItem;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class UploadAssignmentModel {

    private static final int MAX_COMMENT_LENGTH = 1000;
    private static final Path UPLOAD_ROOT = Paths.get("uploads", "assignments")
            .toAbsolutePath().normalize();

    private Connection getConnection() throws SQLException {
        return DBConnection.getConnection();
    }

    public List<AssignmentItem> fetchAssignments(String courseId, String studentId)
            throws SQLException {
        List<AssignmentItem> assignments = new ArrayList<>();
        String sql = "SELECT a.assignment_id, a.title, a.instructions, a.deadline, "
                + "a.allowed_file_types, a.max_file_size_mb, a.allow_late "
                + "FROM assignments a JOIN course c ON c.course_id = a.course_id "
                + "JOIN student s ON s.semester = c.semester "
                + "WHERE a.course_id = ? AND s.student_id = ? ORDER BY a.deadline ASC";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, courseId);
            ps.setString(2, studentId);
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

    public Object[] getSubmission(int assignmentId, String studentId)
            throws SQLException {
        String sql = "SELECT status, submitted_at FROM assignment_submissions "
                + "WHERE assignment_id = ? AND student_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, assignmentId);
            ps.setString(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Object[]{rs.getString("status"), rs.getTimestamp("submitted_at")};
                }
            }
        }
        return null;
    }

    public boolean hasSubmission(int assignmentId, String studentId)
            throws SQLException {
        String sql = "SELECT submission_id FROM assignment_submissions "
                + "WHERE assignment_id = ? AND student_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, assignmentId);
            ps.setString(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean saveSubmission(File file, String comment, int assignmentId, String studentId)
            throws SQLException, IOException {
        String sql = "INSERT INTO assignment_submissions "
                + "(assignment_id, student_id, file_path, comment, status, submitted_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        Path storedFile = null;

        try (Connection con = getConnection()) {
            AssignmentPolicy policy = getPolicy(con, assignmentId, studentId);
            LocalDateTime submittedAt = LocalDateTime.now();
            validateSubmission(file, comment, policy, submittedAt, false);
            storedFile = copyToUploadFolder(file);

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, assignmentId);
                ps.setString(2, studentId);
                ps.setString(3, storedFile.toString());
                ps.setString(4, comment == null ? "" : comment.trim());
                ps.setString(5, submittedAt.isAfter(policy.deadline) ? "Late" : "Submitted");
                ps.setTimestamp(6, Timestamp.valueOf(submittedAt));
                if (ps.executeUpdate() > 0) {
                    return true;
                }
                deleteIfExists(storedFile);
                return false;
            }
        } catch (SQLException | IOException | RuntimeException ex) {
            cleanupAfterFailure(storedFile, ex);
            throw ex;
        }
    }

    public boolean updateSubmission(File file, String comment, int assignmentId, String studentId)
            throws SQLException, IOException {
        String sql = "UPDATE assignment_submissions SET "
                + "file_path = ?, comment = ?, status = ?, submitted_at = ? "
                + "WHERE assignment_id = ? AND student_id = ?";
        Path storedFile = null;

        try (Connection con = getConnection()) {
            AssignmentPolicy policy = getPolicy(con, assignmentId, studentId);
            LocalDateTime submittedAt = LocalDateTime.now();
            validateSubmission(file, comment, policy, submittedAt, true);
            storedFile = copyToUploadFolder(file);

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, storedFile.toString());
                ps.setString(2, comment == null ? "" : comment.trim());
                ps.setString(3, "Submitted");
                ps.setTimestamp(4, Timestamp.valueOf(submittedAt));
                ps.setInt(5, assignmentId);
                ps.setString(6, studentId);
                if (ps.executeUpdate() > 0) {
                    return true;
                }
                deleteIfExists(storedFile);
                return false;
            }
        } catch (SQLException | IOException | RuntimeException ex) {
            cleanupAfterFailure(storedFile, ex);
            throw ex;
        }
    }

    private AssignmentPolicy getPolicy(Connection con, int assignmentId, String studentId)
            throws SQLException {
        String sql = "SELECT a.deadline, a.allowed_file_types, a.max_file_size_mb, a.allow_late "
                + "FROM assignments a JOIN course c ON c.course_id = a.course_id "
                + "JOIN student s ON s.semester = c.semester "
                + "WHERE a.assignment_id = ? AND s.student_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, assignmentId);
            ps.setString(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("The assignment is not available to this student.");
                }
                Timestamp deadline = rs.getTimestamp("deadline");
                if (deadline == null) {
                    throw new SQLException("The assignment has no valid deadline.");
                }
                return new AssignmentPolicy(deadline.toLocalDateTime(),
                        rs.getString("allowed_file_types"), rs.getDouble("max_file_size_mb"),
                        rs.getBoolean("allow_late"));
            }
        }
    }

    private static void validateSubmission(File file, String comment, AssignmentPolicy policy,
                                           LocalDateTime submittedAt, boolean replacing)
            throws IOException {
        if (file == null || !file.isFile() || !file.canRead()) {
            throw new IOException("Choose a readable file.");
        }
        if (comment != null && comment.length() > MAX_COMMENT_LENGTH) {
            throw new IOException("Comments must not exceed " + MAX_COMMENT_LENGTH + " characters.");
        }
        if (Files.size(file.toPath()) == 0) {
            throw new IOException("Empty files cannot be submitted.");
        }

        long maxBytes = (long) (policy.maxFileSizeMb * 1024 * 1024);
        if (policy.maxFileSizeMb <= 0 || Files.size(file.toPath()) > maxBytes) {
            throw new IOException("The file exceeds the assignment's size limit.");
        }

        String extension = extensionOf(file.getName());
        boolean allowed = false;
        if (policy.allowedTypes != null) {
            for (String type : policy.allowedTypes.split(",")) {
                String normalized = type.trim().toLowerCase(Locale.ROOT);
                if (normalized.startsWith(".")) normalized = normalized.substring(1);
                if (extension.equals(normalized)) {
                    allowed = true;
                    break;
                }
            }
        }
        if (!allowed) {
            throw new IOException("This file type is not allowed for the assignment.");
        }

        if (submittedAt.isAfter(policy.deadline) && (!policy.allowLate || replacing)) {
            throw new IOException(replacing
                    ? "A submission can only be replaced before the deadline."
                    : "The deadline has passed and late submissions are disabled.");
        }
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static Path copyToUploadFolder(File file) throws IOException {
        Files.createDirectories(UPLOAD_ROOT);
        String extension = extensionOf(file.getName());
        Path destination = UPLOAD_ROOT.resolve(UUID.randomUUID().toString() + "." + extension)
                .normalize();
        if (!destination.startsWith(UPLOAD_ROOT)) {
            throw new IOException("Invalid upload destination.");
        }
        return Files.copy(file.toPath(), destination);
    }

    private static void deleteIfExists(Path path) throws IOException {
        if (path != null) {
            Files.deleteIfExists(path);
        }
    }

    private static void cleanupAfterFailure(Path path, Exception failure) {
        try {
            deleteIfExists(path);
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private static final class AssignmentPolicy {
        private final LocalDateTime deadline;
        private final String allowedTypes;
        private final double maxFileSizeMb;
        private final boolean allowLate;

        private AssignmentPolicy(LocalDateTime deadline, String allowedTypes,
                                 double maxFileSizeMb, boolean allowLate) {
            this.deadline = deadline;
            this.allowedTypes = allowedTypes;
            this.maxFileSizeMb = maxFileSizeMb;
            this.allowLate = allowLate;
        }
    }
}
