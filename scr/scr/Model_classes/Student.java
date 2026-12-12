package scr.Model_classes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import scr.View.DBConnection;

/**
 * Student model. Holds the student data and performs all database operations
 * for the student, department, admin login and settings tables, using DBConnection for connections.
 */
public class Student {

    private String id;
    private String name;
    private String email;
    private String department;
    private int semester;
    private int adminId;

    public Student(String id, String name, String email, String department, int semester, int adminId) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.department = department;
        this.semester = semester;
        this.adminId = adminId;
    }

    // -------------------- GETTERS / SETTERS --------------------

    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getDepartment() { return department; }
    public int getSemester() { return semester; }
    public int getAdminId() { return adminId; }
    public void setId(String id) { this.id = id; }
    public void setName(String name) { this.name = name; }
    public void setEmail(String email) { this.email = email; }
    public void setDepartment(String department) { this.department = department; }
    public void setSemester(int semester) { this.semester = semester; }

    @Override public String toString() {
        return id + " | " + name + " | " + email + " | " + department;
    }

    // -------------------- DATABASE: SETTINGS (MAX SEMESTERS) --------------------

    private static final String MAX_SEMESTERS_KEY = "max_semesters";

    /** Creates the settings table if it does not exist yet (safe to call every time). */
    private static void ensureSettingsTable(Connection con) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS system_settings ("
                   + "setting_key VARCHAR(50) PRIMARY KEY, "
                   + "setting_value VARCHAR(100) NOT NULL)";
        try (Statement st = con.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    /**
     * Returns the saved maximum number of semesters, or null if the admin has never saved one
     * (or the saved value is not a number).
     */
    public static Integer loadMaxSemesters() throws SQLException {
        String sql = "SELECT setting_value FROM system_settings WHERE setting_key = ?";
        try (Connection con = DBConnection.getConnection()) {
            ensureSettingsTable(con);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, MAX_SEMESTERS_KEY);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return null;
                    try {
                        return Integer.valueOf(rs.getString(1).trim());
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                }
            }
        }
    }

    /** Saves the maximum number of semesters (inserts the row the first time, updates it afterwards). */
    public static void saveMaxSemesters(int value) throws SQLException {
        String sql = "INSERT INTO system_settings (setting_key, setting_value) VALUES (?, ?) "
                   + "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)";
        try (Connection con = DBConnection.getConnection()) {
            ensureSettingsTable(con);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, MAX_SEMESTERS_KEY);
                ps.setString(2, String.valueOf(value));
                ps.executeUpdate();
            }
        }
    }

    // -------------------- DATABASE: ADMIN AUTHENTICATION --------------------

    /** Simple holder for the logged-in admin's details. */
    public static class AdminInfo {
        private final int id;
        private final String name;
        private final String role;

        public AdminInfo(int id, String name, String role) {
            this.id = id;
            this.name = name;
            this.role = role;
        }

        public int getId() { return id; }
        public String getName() { return name; }
        public String getRole() { return role; }
    }

    /** Returns the matching admin, or null if the secret code is wrong. */
    public static AdminInfo authenticateAdmin(String secretCode) throws SQLException {
        String sql = "SELECT admin_id, admin_name, admin_role FROM admin WHERE secret_code = ? LIMIT 1";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, secretCode);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new AdminInfo(
                        rs.getInt("admin_id"),
                        rs.getString("admin_name"),
                        rs.getString("admin_role"));
            }
        }
    }

    // -------------------- DATABASE: DEPARTMENTS --------------------

    /** Loads all department names, in the order they were created. */
    public static List<String> loadDepartments() throws SQLException {
        List<String> names = new ArrayList<>();
        String sql = "SELECT department FROM Department ORDER BY department_id";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                names.add(rs.getString("department"));
            }
        }
        return names;
    }

    /** Inserts a new department. The new department_id is the current highest id plus 1. */
    public static void insertDepartment(String departmentName) throws SQLException {
        String sql = "INSERT INTO Department (department_id, department) "
                   + "SELECT COALESCE(MAX(department_id), 0) + 1, ? FROM Department";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, departmentName);
            ps.executeUpdate();
        }
    }

    /**
     * Deletes a department by name.
     *
     * @return true if a row was deleted, false if no matching department was found
     */
    public static boolean deleteDepartment(String departmentName) throws SQLException {
        String sql = "DELETE FROM Department WHERE department = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, departmentName);
            return ps.executeUpdate() > 0;
        }
    }

    /** Counts the students (of every admin) currently assigned to the given department. */
    public static int countStudentsInDepartment(String departmentName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM student WHERE department = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, departmentName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    // -------------------- DATABASE: STUDENT CRUD --------------------

    /** Loads every student that belongs to the given admin. */
    public static List<Student> loadAll(int adminId) throws SQLException {
        List<Student> students = new ArrayList<>();
        String sql = "SELECT student_id, student_name, student_email, semester, department, admin_id "
                   + "FROM student WHERE admin_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, adminId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    students.add(new Student(
                            rs.getString("student_id"),
                            rs.getString("student_name"),
                            rs.getString("student_email"),
                            rs.getString("department"),
                            rs.getInt("semester"),
                            rs.getInt("admin_id")));
                }
            }
        }
        return students;
    }

    /** Inserts this student into the database. */
    public void insert() throws SQLException {
        String sql = "INSERT INTO student (student_id, student_name, student_email, semester, department, admin_id) "
                   + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, name);
            ps.setString(3, email);
            ps.setInt(4, semester);
            ps.setString(5, department);
            ps.setInt(6, adminId);
            ps.executeUpdate();
        }
    }

    /**
     * Updates this student's record with the new values. The fields of this object
     * are changed only if the database update succeeds.
     *
     * @return true if a row was updated, false if no matching record was found
     */
    public boolean update(String newId, String newName, String newEmail,
                          String newDepartment, int newSemester) throws SQLException {
        String sql = "UPDATE student SET student_id=?, student_name=?, student_email=?, semester=?, department=? "
                   + "WHERE student_id=? AND admin_id=?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, newId);
            ps.setString(2, newName);
            ps.setString(3, newEmail);
            ps.setInt(4, newSemester);
            ps.setString(5, newDepartment);
            ps.setString(6, id);       // current (old) id
            ps.setInt(7, adminId);
            if (ps.executeUpdate() == 0) return false;
        }
        this.id = newId;
        this.name = newName;
        this.email = newEmail;
        this.department = newDepartment;
        this.semester = newSemester;
        return true;
    }

    /**
     * Deletes this student from the database.
     *
     * @return true if a row was deleted, false if no matching record was found
     */
    public boolean delete() throws SQLException {
        String sql = "DELETE FROM student WHERE student_id = ? AND admin_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setInt(2, adminId);
            return ps.executeUpdate() > 0;
        }
    }
}