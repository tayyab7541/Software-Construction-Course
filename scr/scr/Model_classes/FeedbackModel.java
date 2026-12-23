package scr.Model_classes;

import scr.Database.DBConnection;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * MODEL: domain entities, business rules and ALL database access for the
 * "Provide Feedback" use case. Knows nothing about Swing or the controller.
 */
public class FeedbackModel {

    // ---------- Business rules ----------
    public static final int MAX_COMMENT_LENGTH = 1000;
    public static final int MIN_MARKS = 0;
    public static final int MAX_MARKS = 100;

    // ---------- Schema names (change here only if your DB differs) ----------
    private static final String COL_FEEDBACK_COMMENT = "comment";          // schema: feedback.comment
    private static final String COL_SUBMISSION_DATE  = "submitted_at";

    // ================= DOMAIN ENTITIES =================

    public static class Course {
        private final String id;
        private final String title;

        public Course(String id, String title) {
            this.id = id;
            this.title = title;
        }

        public String getId()    { return id; }
        public String getTitle() { return title; }

        @Override
        public String toString() { return id + " - " + title; }
    }

    public static class Assignment {
        private final int id;
        private final String courseId;
        private final String title;

        public Assignment(int id, String courseId, String title) {
            this.id = id;
            this.courseId = courseId;
            this.title = title;
        }

        public int getId()          { return id; }
        public String getCourseId() { return courseId; }
        public String getTitle()    { return title; }

        @Override
        public String toString() { return title; }
    }

    /** One version row from assignment_submissions. */
    public static class Submission {
        private final int assignmentId;
        private final String studentId;
        private final String studentName;
        private final int versionNo;
        private final String filePath;
        private final String submissionDate;

        public Submission(int assignmentId, String studentId, String studentName,
                          int versionNo, String filePath, String submissionDate) {
            this.assignmentId = assignmentId;
            this.studentId = studentId;
            this.studentName = studentName;
            this.versionNo = versionNo;
            this.filePath = filePath;
            this.submissionDate = submissionDate;
        }

        public int getAssignmentId()      { return assignmentId; }
        public String getStudentId()      { return studentId; }
        public String getStudentName()    { return studentName; }
        public int getVersionNo()         { return versionNo; }
        public String getFilePath()       { return filePath == null ? "" : filePath; }
        public String getSubmissionDate() { return submissionDate == null ? "" : submissionDate; }

        public String getFileName() {
            return getFilePath().isEmpty() ? "N/A" : new File(getFilePath()).getName();
        }

        @Override
        public String toString() {
            return studentName + " (" + studentId + ") - Version " + versionNo;
        }
    }

    /** Feedback given by a teacher for one student's assignment. Owns its validation rules. */
    public static class Feedback {
        private final String teacherId;
        private final String studentId;
        private final int assignmentId;
        private final String comment;
        private final int marks;

        public Feedback(String teacherId, String studentId, int assignmentId,
                        String comment, int marks) {
            this.teacherId = teacherId == null ? "" : teacherId;
            this.studentId = studentId;
            this.assignmentId = assignmentId;
            this.comment = comment == null ? "" : comment;
            this.marks = marks;
        }

        public String getTeacherId()  { return teacherId; }
        public String getStudentId()  { return studentId; }
        public int getAssignmentId()  { return assignmentId; }
        public String getComment()    { return comment; }
        public int getMarks()         { return marks; }

        public boolean isEmpty() { return comment.isEmpty() && marks == 0; }

        /** @return error message, or null if the feedback is valid. */
        public String validate() {
            if (teacherId.isEmpty()) {
                return "Teacher ID is missing. Please log in again.";
            }
            if (marks < MIN_MARKS || marks > MAX_MARKS) {
                return "Marks must be a whole number between " + MIN_MARKS + " and " + MAX_MARKS + ".";
            }
            if (comment.length() > MAX_COMMENT_LENGTH) {
                return "Comments must not exceed " + MAX_COMMENT_LENGTH
                        + " characters (currently " + comment.length() + ").";
            }
            return null;
        }
    }

    // ================= DATABASE ACCESS =================

    // Each operation owns and closes its database connection.
    private Connection getConnection() throws SQLException {
        Connection con = DBConnection.getConnection();
        if (con == null || con.isClosed()) {
            throw new SQLException("Database connection failed.");
        }
        return con;
    }

    /** course(course_id, course_title, course_credits, semester, Admin_id, Teacher_id) */
    public List<Course> getCoursesForTeacher(String teacherId) throws SQLException {
        List<Course> list = new ArrayList<>();
        String sql = "SELECT course_id, course_title FROM course "
                   + "WHERE Teacher_id = ? ORDER BY course_id";

        try (Connection con = getConnection();
             PreparedStatement pst = con.prepareStatement(sql)) {
            pst.setString(1, teacherId);
            try (ResultSet rs = pst.executeQuery()) {
                while (rs.next()) {
                    list.add(new Course(rs.getString("course_id"), rs.getString("course_title")));
                }
            }
        }
        return list;
    }

    /** assignments(assignment_id, title, deadline, course_id) */
    public List<Assignment> getAssignmentsForCourse(String courseId, String teacherId) throws SQLException {
        List<Assignment> list = new ArrayList<>();
        String sql = "SELECT a.assignment_id, a.title FROM assignments a "
                   + "JOIN course c ON c.course_id = a.course_id "
                   + "WHERE a.course_id = ? AND c.Teacher_id = ? ORDER BY a.assignment_id DESC";

        try (Connection con = getConnection();
             PreparedStatement pst = con.prepareStatement(sql)) {
            pst.setString(1, courseId);
            pst.setString(2, teacherId);
            try (ResultSet rs = pst.executeQuery()) {
                while (rs.next()) {
                    list.add(new Assignment(rs.getInt("assignment_id"), courseId, rs.getString("title")));
                }
            }
        }
        return list;
    }

    /** assignment_submissions joined with student for the student's name. */
    public List<Submission> getSubmissions(int assignmentId, String teacherId) throws SQLException {
        String sql = "SELECT s.student_id, s.version_no, s.file_path, "
                   + "s.`" + COL_SUBMISSION_DATE + "` AS sub_date, "
                   + "st.student_name AS student_name "
                   + "FROM assignment_submissions s "
                   + "JOIN assignments a ON a.assignment_id = s.assignment_id "
                   + "JOIN course c ON c.course_id = a.course_id "
                   + "LEFT JOIN student st ON s.student_id = st.student_id "
                   + "WHERE s.assignment_id = ? AND c.Teacher_id = ? "
                   + "ORDER BY s.student_id, s.version_no DESC";

        List<Submission> list = new ArrayList<>();

        try (Connection con = getConnection();
             PreparedStatement pst = con.prepareStatement(sql)) {
            pst.setInt(1, assignmentId);
            pst.setString(2, teacherId);
            try (ResultSet rs = pst.executeQuery()) {
                while (rs.next()) {
                    String studentId = rs.getString("student_id");
                    String name = rs.getString("student_name");
                    if (name == null || name.trim().isEmpty()) {
                        name = studentId;
                    }
                    list.add(new Submission(assignmentId, studentId, name,
                            rs.getInt("version_no"), rs.getString("file_path"),
                            rs.getString("sub_date")));
                }
            }
        }
        return list;
    }

    /** @return saved feedback for (student, assignment), or null if none exists. */
    public Feedback findFeedback(String teacherId, String studentId, int assignmentId) throws SQLException {
        String sql = "SELECT f.teacher_id, f.`" + COL_FEEDBACK_COMMENT + "` AS fb_comment, f.marks "
                   + "FROM feedback f "
                   + "JOIN assignments a ON a.assignment_id = f.assignment_id "
                   + "JOIN course c ON c.course_id = a.course_id "
                   + "WHERE c.Teacher_id = ? AND f.student_id = ? AND f.assignment_id = ?";

        try (Connection con = getConnection();
             PreparedStatement pst = con.prepareStatement(sql)) {
            pst.setString(1, teacherId);
            pst.setString(2, studentId);
            pst.setInt(3, assignmentId);
            try (ResultSet rs = pst.executeQuery()) {
                if (!rs.next()) return null;

                int marks = rs.getInt("marks");
                if (rs.wasNull()) marks = 0;

                return new Feedback(rs.getString("teacher_id"), studentId, assignmentId,
                        rs.getString("fb_comment"), marks);
            }
        }
    }

    /** Inserts or updates feedback (row identified by student_id + assignment_id), in one transaction. */
    public void saveFeedback(Feedback f) throws SQLException {
        String checkSql = "SELECT feedback_id FROM feedback WHERE student_id = ? AND assignment_id = ?";
        String insertSql = "INSERT INTO feedback (`" + COL_FEEDBACK_COMMENT
                + "`, teacher_id, student_id, assignment_id, marks) VALUES (?, ?, ?, ?, ?)";
        String updateSql = "UPDATE feedback SET `" + COL_FEEDBACK_COMMENT
                + "` = ?, teacher_id = ?, marks = ? WHERE student_id = ? AND assignment_id = ?";

        Connection con = getConnection();
        boolean originalAutoCommit = con.getAutoCommit();
        con.setAutoCommit(false);

        try {
            boolean exists;
            try (PreparedStatement check = con.prepareStatement(checkSql)) {
                String authorizationSql =
                        "SELECT 1 FROM course c "
                        + "JOIN assignments a ON a.course_id = c.course_id "
                        + "JOIN assignment_submissions s ON s.assignment_id = a.assignment_id "
                        + "WHERE c.Teacher_id = ? AND s.student_id = ? AND a.assignment_id = ?";
                try (PreparedStatement authorization = con.prepareStatement(authorizationSql)) {
                    authorization.setString(1, f.getTeacherId());
                    authorization.setString(2, f.getStudentId());
                    authorization.setInt(3, f.getAssignmentId());
                    try (ResultSet rs = authorization.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("You are not authorized to grade this submission.");
                        }
                    }
                }

                check.setString(1, f.getStudentId());
                check.setInt(2, f.getAssignmentId());
                try (ResultSet rs = check.executeQuery()) {
                    exists = rs.next();
                }
            }

            if (exists) {
                try (PreparedStatement up = con.prepareStatement(updateSql)) {
                    up.setString(1, f.getComment());
                    up.setString(2, f.getTeacherId());
                    up.setInt(3, f.getMarks());
                    up.setString(4, f.getStudentId());
                    up.setInt(5, f.getAssignmentId());
                    up.executeUpdate();
                }
            } else {
                try (PreparedStatement in = con.prepareStatement(insertSql)) {
                    in.setString(1, f.getComment());
                    in.setString(2, f.getTeacherId());
                    in.setString(3, f.getStudentId());
                    in.setInt(4, f.getAssignmentId());
                    in.setInt(5, f.getMarks());
                    in.executeUpdate();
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
}