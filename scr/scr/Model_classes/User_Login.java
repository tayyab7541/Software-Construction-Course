package scr.Model_classes;

import scr.Database.DBConnection;

import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

/**
 * MODEL layer for the login screen and the dashboard that follows it.
 * Flow: LoginScreen (view) -> LoginController -> User_Login (this file) -> database.
 *
 * Each role is checked against its own account table and its salted credential row.
 */
public class User_Login {

    public enum Role {
        //          button text        table      id column     name column
        STUDENT("Student", "student", "student_id", "student_name"),
        TEACHER("Faculty", "teacher", "teacher_id", "teacher_name"),
        ADMIN  ("Admin",   "admin",   "Admin_id",   "Admin_name");

        private final String label;
        private final String table;
        private final String idColumn;
        private final String nameColumn;

        Role(String label, String table, String idColumn, String nameColumn) {
            this.label = label;
            this.table = table;
            this.idColumn = idColumn;
            this.nameColumn = nameColumn;
        }

        public String getLabel() { return label; }

        @Override public String toString() { return label; }
    }

    private Connection getConnection() throws SQLException {
        Connection con = DBConnection.getConnection();
        if (con == null || con.isClosed()) {
            throw new SQLException("Database connection failed.");
        }
        return con;
    }

    // ===================== LOGIN CHECK =====================

    /**
     * Checks the account and its salted password hash in the table of the given role.
     *
     * @return the user's name if the id and password match, or null if they do not
     */
    public String authenticate(Role role, String id, char[] password)
            throws SQLException, GeneralSecurityException {
        if (role == null || id == null || id.trim().isEmpty() || password == null) {
            return null;
        }

        String sql = "SELECT account." + role.nameColumn + " AS account_name, "
                   + "credential.password_salt, credential.password_hash, credential.iterations "
                   + "FROM " + role.table + " account "
                   + "JOIN user_credentials credential ON credential.user_role = ? "
                   + "AND credential.user_id = account." + role.idColumn
                   + " WHERE account." + role.idColumn + " = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, role.name());
            ps.setString(2, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                boolean valid = PasswordHasher.verify(password, rs.getBytes("password_salt"),
                        rs.getBytes("password_hash"), rs.getInt("iterations"));
                return valid ? rs.getString("account_name") : null;
            }
        }
    }

    /**
     * Creates or resets a password for an existing account. Intended for an
     * operator-run provisioning command, not exposed through the student UI.
     */
    public void setPassword(Role role, String id, char[] password)
            throws SQLException, GeneralSecurityException {
        if (role == null || id == null || id.trim().isEmpty() || id.length() > 100
                || password == null) {
            throw new IllegalArgumentException("Role and account ID are required.");
        }

        try {
            PasswordHasher.EncodedPassword encoded = PasswordHasher.hash(password);
            String accountSql = "SELECT 1 FROM " + role.table + " WHERE " + role.idColumn + " = ?";
            String credentialSql = "INSERT INTO user_credentials "
                    + "(user_role, user_id, password_salt, password_hash, iterations) VALUES (?, ?, ?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE password_salt = VALUES(password_salt), "
                    + "password_hash = VALUES(password_hash), iterations = VALUES(iterations), "
                    + "updated_at = CURRENT_TIMESTAMP";

            try (Connection con = getConnection();
                 PreparedStatement account = con.prepareStatement(accountSql)) {
                account.setString(1, id);
                try (ResultSet rs = account.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("No " + role.getLabel().toLowerCase()
                                + " account exists with the supplied ID.");
                    }
                }

                try (PreparedStatement credential = con.prepareStatement(credentialSql)) {
                    credential.setString(1, role.name());
                    credential.setString(2, id);
                    credential.setBytes(3, encoded.getSalt());
                    credential.setBytes(4, encoded.getHash());
                    credential.setInt(5, encoded.getIterations());
                    credential.executeUpdate();
                }
            }
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    // ===================== STUDENT: UPCOMING ASSIGNMENTS =====================

    /**
     * Assignments that are not past their deadline, for the courses of the student's own semester
     * (student.semester = course.semester), earliest deadline first.
     * A teacher uploading an assignment already creates the "assignments" row.
     * If you later add an enrollment table, change only this SQL.
     */
    public List<AssignmentDeadline> loadUpcomingAssignments(String studentId) throws Exception {
        List<AssignmentDeadline> list = new ArrayList<>();

        String sql = "SELECT a.title, a.deadline, a.course_id, c.course_title"
                   + " FROM assignments a"
                   + " JOIN course c  ON c.course_id = a.course_id"
                   + " JOIN student s ON s.semester = c.semester"
                   + " WHERE s.student_id = ? AND a.deadline >= ?"
                   + " ORDER BY a.deadline ASC";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp due = rs.getTimestamp("deadline");
                    list.add(new AssignmentDeadline(
                        rs.getString("course_id"),
                        rs.getString("course_title"),
                        rs.getString("title"),
                        due == null ? null : due.toLocalDateTime()));
                }
            }
        }
        return list;
    }

    /** One upcoming assignment. */
    public static class AssignmentDeadline {
        private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

        private final String courseId;
        private final String courseTitle;
        private final String title;
        private final LocalDateTime dueDate;

        public AssignmentDeadline(String courseId, String courseTitle, String title, LocalDateTime dueDate) {
            this.courseId = courseId;
            this.courseTitle = courseTitle;
            this.title = title;
            this.dueDate = dueDate;
        }

        public String getCourseId()       { return courseId; }
        public String getCourseTitle()    { return courseTitle; }
        public String getTitle()          { return title; }
        public LocalDateTime getDueDate() { return dueDate; }

        /** "in 3 day(s)", "in 5 hour(s)" or "less than an hour left". */
        private String timeLeft() {
            if (dueDate == null) return "";
            Duration left = Duration.between(LocalDateTime.now(), dueDate);
            if (left.toDays() >= 1) return "in " + left.toDays() + " day(s)";
            if (left.toHours() >= 1) return "in " + left.toHours() + " hour(s)";
            return "less than an hour left";
        }

        @Override
        public String toString() {
            return courseId + " - " + courseTitle
                + "  |  " + title
                + "  |  Due " + (dueDate == null ? "N/A" : dueDate.format(FORMAT))
                + "  (" + timeLeft() + ")";
        }
    }
}