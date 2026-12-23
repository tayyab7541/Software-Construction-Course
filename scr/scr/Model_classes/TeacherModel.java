package scr.Model_classes;

import scr.Database.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TeacherModel {

    public List<TeacherRecord> loadAll(int adminId) throws SQLException {
        String sql = "SELECT teacher_id, teacher_name, email, phone "
                   + "FROM teacher WHERE admin_id = ? ORDER BY teacher_name";
        List<TeacherRecord> teachers = new ArrayList<>();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, adminId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    teachers.add(new TeacherRecord(
                            rs.getString("teacher_id"),
                            rs.getString("teacher_name"),
                            rs.getString("email"),
                            rs.getString("phone")));
                }
            }
        }
        return teachers;
    }

    public void insert(String id, String name, String email, String phone,
                       int adminId, String password) throws SQLException {
        String sql = "INSERT INTO teacher "
                   + "(teacher_id, teacher_name, email, phone, admin_id, `password`) "
                   + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, name);
            ps.setString(3, email);
            ps.setString(4, phone);
            ps.setInt(5, adminId);
            ps.setString(6, password);
            ps.executeUpdate();
        }
    }

    public boolean update(String id, String name, String email, String phone,
                          int adminId, String password) throws SQLException {
        boolean changePassword = password != null && !password.isEmpty();
        String sql = changePassword
                ? "UPDATE teacher SET teacher_name = ?, email = ?, phone = ?, `password` = ? "
                    + "WHERE teacher_id = ? AND admin_id = ?"
                : "UPDATE teacher SET teacher_name = ?, email = ?, phone = ? "
                    + "WHERE teacher_id = ? AND admin_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, phone);
            if (changePassword) {
                ps.setString(4, password);
                ps.setString(5, id);
                ps.setInt(6, adminId);
            } else {
                ps.setString(4, id);
                ps.setInt(5, adminId);
            }
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(String id, int adminId) throws SQLException {
        String sql = "DELETE FROM teacher WHERE teacher_id = ? AND admin_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setInt(2, adminId);
            return ps.executeUpdate() > 0;
        }
    }

    public static final class TeacherRecord {
        private final String id;
        private final String name;
        private final String email;
        private final String phone;

        public TeacherRecord(String id, String name, String email, String phone) {
            this.id = id;
            this.name = name;
            this.email = email;
            this.phone = phone;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getEmail() { return email; }
        public String getPhone() { return phone; }
    }
}
