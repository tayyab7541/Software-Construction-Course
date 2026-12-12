package scr.Model_classes;

import scr.View.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * MODEL layer for the login screen and the dashboard that follows it.
 * Flow: LoginScreen (view) -> LoginController -> User_Login (this file) -> database.
 *
 * Each role is checked against its own table. If your tables use other column
 * names, or you add a real password column, change ONLY the Role constants below.
 */
public class User_Login {

    public enum Role {
        //          button text        table      id column     name column     password column
        STUDENT("Student", "student", "student_id", "student_name", "student_email"),   // no password column yet: email is used
        TEACHER("Faculty", "teacher", "teacher_id", "teacher_name", "email"),           // no password column yet: email is used
        ADMIN  ("Admin",   "admin",   "Admin_id",   "Admin_name",   "secret_code");     // secret_code acts as the password

        private final String label;
        private final String table;
        private final String idColumn;
        private final String nameColumn;
        private final String passwordColumn;

        Role(String label, String table, String idColumn, String nameColumn, String passwordColumn) {
            this.label = label;
            this.table = table;
            this.idColumn = idColumn;
            this.nameColumn = nameColumn;
            this.passwordColumn = passwordColumn;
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
     * Checks the id and password in the table of the given role.
     *
     * @return the user's name if the id and password match, or null if they do not
     * @throws Exception if the database cannot be reached
     */
    public String authenticate(Role role, String id, String password) throws Exception {
        // table/column names come from the Role enum (never from user input), the values are bound
        String sql = "SELECT " + role.nameColumn
                   + " FROM " + role.table
                   + " WHERE " + role.idColumn + " = ? AND " + role.passwordColumn + " = ?";

        Connection con = getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, password);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    // ===================== STUDENT: UPCOMING ASSIGNMENTS =====================

    /**
     * Assignments that are not past their deadline, for the courses of the student's own semester
     * (student.semester = course.semester), earliest deadline first.
     * A teacher uploading an assignment already creates the "assignment" row (title, due_date, course_id).
     * If you later add an enrollment table, change only this SQL.
     */
    public List<AssignmentDeadline> loadUpcomingAssignments(String studentId) throws Exception {
        List<AssignmentDeadline> list = new ArrayList<>();

        String sql = "SELECT a.title, a.due_date, a.course_id, c.course_title"
                   + " FROM assignment a"
                   + " JOIN course c  ON c.course_id = a.course_id"
                   + " JOIN student s ON s.semester = c.semester"
                   + " WHERE s.student_id = ? AND a.due_date >= ?"
                   + " ORDER BY a.due_date ASC";

        Connection con = getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp due = rs.getTimestamp("due_date");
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