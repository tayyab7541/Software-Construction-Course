package scr.Model_classes;

import scr.Database.DBConnection;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ManageCoursesModel {

    private Connection getConnection() throws SQLException {
        Connection con = DBConnection.getConnection();

        if (con == null || con.isClosed()) {
            throw new SQLException("Could not connect to the database.");
        }
        return con;
    }

    // Reads all course records from the database.
    public List<Object[]> fetchCourses() throws SQLException {
        List<Object[]> courses = new ArrayList<>();

        String sql = "SELECT course_id, course_title, course_credits, "
                   + "semester, teacher_id FROM course";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Object[] course = {
                    rs.getString("course_id"),
                    rs.getString("course_title"),
                    rs.getInt("course_credits"),
                    rs.getString("semester"),
                    rs.getString("teacher_id")
                };
                courses.add(course);
            }
        }
        return courses;
    }

    public List<TeacherOption> fetchTeachers() throws SQLException {
        List<TeacherOption> teachers = new ArrayList<>();
        String sql = "SELECT teacher_id, teacher_name FROM teacher ORDER BY teacher_name";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                teachers.add(new TeacherOption(
                        rs.getString("teacher_id"),
                        rs.getString("teacher_name")));
            }
        }
        return teachers;
    }

    public boolean insertCourse(String courseId, String title,
                                 int credits, String semester, int adminId, String teacherId)
            throws SQLException {
        String sql = "INSERT INTO course "
                   + "(course_id, course_title, course_credits, semester, admin_id, teacher_id) "
                   + "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, courseId);
            ps.setString(2, title);
            ps.setInt(3, credits);
            ps.setString(4, semester);
            ps.setInt(5, adminId);
            ps.setString(6, teacherId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateCourse(String courseId, String title,
                                 int credits, String semester, String teacherId)
            throws SQLException {
        String sql = "UPDATE course SET course_title = ?, "
                   + "course_credits = ?, semester = ?, teacher_id = ? "
                   + "WHERE course_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setInt(2, credits);
            ps.setString(3, semester);
            ps.setString(4, teacherId);
            ps.setString(5, courseId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean removeCourse(String code) throws SQLException {
        String sql = "DELETE FROM course WHERE course_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, code);
            return ps.executeUpdate() > 0;
        }
    }

    public static final class TeacherOption {
        private final String id;
        private final String name;

        public TeacherOption(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String getId() {
            return id;
        }

        @Override
        public String toString() {
            return name + " (" + id + ")";
        }
    }
}
