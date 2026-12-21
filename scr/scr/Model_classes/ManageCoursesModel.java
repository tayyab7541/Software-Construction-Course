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
                   + "semester FROM course";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Object[] course = {
                    rs.getString("course_id"),
                    rs.getString("course_title"),
                    rs.getInt("course_credits"),
                    rs.getString("semester")
                };
                courses.add(course);
            }
        }
        return courses;
    }

    public boolean insertCourse(String courseId, String title,
                                 int credits, String semester)
            throws SQLException {
        String sql = "INSERT INTO course "
                   + "(course_id, course_title, course_credits, semester) "
                   + "VALUES (?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, courseId);
            ps.setString(2, title);
            ps.setInt(3, credits);
            ps.setString(4, semester);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateCourse(String courseId, String title,
                                 int credits, String semester)
            throws SQLException {
        String sql = "UPDATE course SET course_title = ?, "
                   + "course_credits = ?, semester = ? "
                   + "WHERE course_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setInt(2, credits);
            ps.setString(3, semester);
            ps.setString(4, courseId);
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
}
