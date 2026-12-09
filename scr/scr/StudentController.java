package scr;

import scr.Manage_student.Student;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class StudentController {

    // Update these values if your MySQL configuration is different.
    private static final String DB_URL = "jdbc:mysql://localhost:3306/QAU_Student_Management";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "";

    public static final int MIN_SEMESTERS = 1;
    public static final int MAX_SEMESTERS_LIMIT = 20;
    public static final int DEFAULT_MAX_SEMESTERS = 8;
    public static final int ID_LENGTH = 10;
    public static final int NAME_MAX_LENGTH = 50;

    private static final int MAX_AUTH_ATTEMPTS = 3;
    private static final Pattern ID_PATTERN = Pattern.compile("[0-9]{10}");
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z]+( [A-Za-z]+)*");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final Manage_student view;
    private final Map<String, Student> studentsById = new HashMap<>();
    private int loggedInAdminId = -1;
    private String loggedInAdminName = "";
    private String loggedInAdminRole = "";

    private String studentId = "";
    private String studentName = "";
    private String studentEmail = "";
    private String selectedDepartment = "";
    private int selectedSemester = 1;
    private int viewSemester = 1;
    private int maxSemesters = DEFAULT_MAX_SEMESTERS;

    public StudentController(Manage_student view) {
        this.view = view;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }

    // -------------------- ADMIN AUTHENTICATION --------------------

    public boolean authenticate() {
        for (int attempt = 1; attempt <= MAX_AUTH_ATTEMPTS; attempt++) {
            char[] secret = view.askSecretWord(attempt == 1
                    ? "Enter your admin secret code:"
                    : "Incorrect secret code. Attempt " + attempt + " of " + MAX_AUTH_ATTEMPTS
                      + ".\nEnter your admin secret code:");
            if (secret == null) return false;

            boolean accepted;
            try {
                accepted = verifySecretWord(secret);
            } catch (SQLException ex) {
                view.showError("Database Connection Error",
                        "Could not verify admin credentials. Check MySQL and DB settings.\n" + ex.getMessage());
                return false;
            } finally {
                java.util.Arrays.fill(secret, '\0');
            }

            if (accepted) {
                view.showMessage("Welcome " + loggedInAdminName + " (" + loggedInAdminRole + ").");
                return true;
            }
        }
        view.showError("Access Denied", "Incorrect secret code. Too many failed attempts.");
        return false;
    }

    // This follows the requested schema where secret_code is stored in admin.
    // For a production system, store a salted password hash instead of plain text.
    private boolean verifySecretWord(char[] secret) throws SQLException {
        String code = new String(secret);
        String sql = "SELECT admin_id, admin_name, admin_role FROM admin WHERE secret_code = ? LIMIT 1";
        try (Connection con = getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return false;
                loggedInAdminId = rs.getInt("admin_id");
                loggedInAdminName = rs.getString("admin_name");
                loggedInAdminRole = rs.getString("admin_role");
                return true;
            }
        }
    }

    // Retina hardware is not connected. This remains a clearly marked demo step.
    private boolean verifyRetinaScan() {
        return true;
    }

    // -------------------- STARTUP / INPUT --------------------

    public void init() {
        try {
            ensureSettingsRow();
            maxSemesters = loadMaxSemestersFromDatabase();
            view.setSemesterCount(maxSemesters);
            view.setMaxSemesterSpinner(maxSemesters);
            loadStudentsFromDatabase();
            viewSemester = view.getViewSemesterNumber();
            showCurrentSemesterStudents();
            view.setStatus("Connected to database. Logged in as " + loggedInAdminName + ".");
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not initialize application:\n" + ex.getMessage());
            view.setStatus("Database initialization failed.");
        }
        captureInput();
    }

    public void captureInput() {
        studentId = view.getIdInput();
        studentName = view.getNameInput().replaceAll("\\s+", " ");
        studentEmail = view.getEmailInput();
        selectedDepartment = view.getSelectedDepartment();
        selectedSemester = view.getFormSemesterNumber();
    }

    public void onViewSemesterChanged() {
        viewSemester = view.getViewSemesterNumber();
        showCurrentSemesterStudents();
        clearFields();
    }

    public void onStudentSelected(Student student) {
        if (student != null) {
            view.setFormData(student);
            captureInput();
        }
    }

    private void showCurrentSemesterStudents() {
        List<Student> result = new ArrayList<>();
        for (Student student : studentsById.values()) {
            if (student.getSemester() == viewSemester) result.add(student);
        }
        result.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        view.showStudents(result);
    }

    // -------------------- SETTINGS --------------------

    private void ensureSettingsRow() throws SQLException {
        String sql = "INSERT IGNORE INTO settings (setting_id, max_semesters) VALUES (1, ?)";
        try (Connection con = getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, DEFAULT_MAX_SEMESTERS);
            ps.executeUpdate();
        }
    }

    private int loadMaxSemestersFromDatabase() throws SQLException {
        String sql = "SELECT max_semesters FROM settings WHERE setting_id = 1";
        try (Connection con = getConnection(); PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt("max_semesters") : DEFAULT_MAX_SEMESTERS;
        }
    }

    public void applyMaxSemesters() {
        int requested = view.getMaxSemesterInput();
        if (requested < MIN_SEMESTERS || requested > MAX_SEMESTERS_LIMIT) {
            view.showError("Invalid Semester Count", "Semesters must be between 1 and 20.");
            view.setMaxSemesterSpinner(maxSemesters);
            return;
        }
        if (requested == maxSemesters) {
            view.showMessage("Maximum semesters is already " + maxSemesters + ".");
            return;
        }
        int highestUsed = 0;
        for (Student s : studentsById.values()) highestUsed = Math.max(highestUsed, s.getSemester());
        if (requested < highestUsed) {
            view.showError("Cannot Reduce Semesters", "Students are enrolled in "
                    + Manage_student.semesterLabel(highestUsed) + ".");
            view.setMaxSemesterSpinner(maxSemesters);
            return;
        }
        if (!view.confirm("Confirm Policy Change", "Change maximum semesters from "
                + maxSemesters + " to " + requested + "?")) {
            view.setMaxSemesterSpinner(maxSemesters);
            return;
        }
        String sql = "UPDATE settings SET max_semesters = ? WHERE setting_id = 1";
        try (Connection con = getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, requested);
            ps.executeUpdate();
            maxSemesters = requested;
            view.setSemesterCount(maxSemesters);
            viewSemester = view.getViewSemesterNumber();
            showCurrentSemesterStudents();
            clearFields();
            view.showMessage("Maximum semesters updated successfully.");
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not update settings:\n" + ex.getMessage());
        }
    }

    // -------------------- STUDENT CRUD --------------------

    private void loadStudentsFromDatabase() throws SQLException {
        studentsById.clear();
        String sql = "SELECT student_id, student_name, student_email, semester, department, admin_id FROM student";
        try (Connection con = getConnection(); PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Student s = new Student(
                        rs.getString("student_id"),
                        rs.getString("student_name"),
                        rs.getString("student_email"),
                        rs.getString("department"),
                        rs.getInt("semester"),
                        rs.getInt("admin_id"));
                studentsById.put(s.getId(), s);
            }
        }
    }

    private boolean validateFields() {
        if (studentId.isEmpty() || studentName.isEmpty() || studentEmail.isEmpty()) {
            view.showMessage("Please fill student ID, name and email.");
            return false;
        }
        if (!ID_PATTERN.matcher(studentId).matches()) {
            view.showError("Invalid Student ID", "Student ID must contain exactly 10 digits.");
            view.focusIdField();
            return false;
        }
        if (!NAME_PATTERN.matcher(studentName).matches()) {
            view.showError("Invalid Student Name", "Name can contain letters and spaces only.");
            view.focusNameField();
            return false;
        }
        if (!EMAIL_PATTERN.matcher(studentEmail).matches()) {
            view.showError("Invalid Email", "Enter a valid email address.");
            view.focusEmailField();
            return false;
        }
        if (view.getSelectedDepartmentIndex() == 0) {
            view.showMessage("Please select a department.");
            return false;
        }
        if (selectedSemester < 1 || selectedSemester > maxSemesters) {
            view.showMessage("Please select a valid semester.");
            return false;
        }
        return true;
    }

    public void addStudent() {
        captureInput();
        if (!validateFields()) return;
        if (studentsById.containsKey(studentId)) {
            view.showMessage("Student ID already exists.");
            return;
        }
        if (!view.confirm("Confirm Action", "Are you sure you want to add this student?")) return;

        String sql = "INSERT INTO student (student_id, student_name, student_email, semester, department, admin_id) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.setString(2, studentName);
            ps.setString(3, studentEmail);
            ps.setInt(4, selectedSemester);
            ps.setString(5, selectedDepartment);
            ps.setInt(6, loggedInAdminId);
            ps.executeUpdate();

            Student s = new Student(studentId, studentName, studentEmail,
                    selectedDepartment, selectedSemester, loggedInAdminId);
            studentsById.put(s.getId(), s);
            showCurrentSemesterStudents();
            view.showMessage("Student added successfully.");
            clearFields();
            view.setStatus("Student saved to database.");
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not add student:\n" + ex.getMessage());
        }
    }

    public void updateStudent() {
        Student selected = view.getSelectedStudent();
        if (selected == null) {
            view.showMessage("Please select a student from the list first.");
            return;
        }
        captureInput();
        if (!validateFields()) return;
        Student duplicate = studentsById.get(studentId);
        if (duplicate != null && duplicate != selected) {
            view.showMessage("Another student already uses this Student ID.");
            return;
        }
        if (!view.confirm("Confirm Update", "Update this student's record?")) return;

        String oldId = selected.getId();
        String sql = "UPDATE student SET student_id=?, student_name=?, student_email=?, semester=?, department=? WHERE student_id=?";
        try (Connection con = getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.setString(2, studentName);
            ps.setString(3, studentEmail);
            ps.setInt(4, selectedSemester);
            ps.setString(5, selectedDepartment);
            ps.setString(6, oldId);
            int changed = ps.executeUpdate();
            if (changed == 0) {
                view.showMessage("No student record was updated. Refresh and try again.");
                return;
            }
            studentsById.remove(oldId);
            selected.setId(studentId);
            selected.setName(studentName);
            selected.setEmail(studentEmail);
            selected.setDepartment(selectedDepartment);
            selected.setSemester(selectedSemester);
            studentsById.put(selected.getId(), selected);
            showCurrentSemesterStudents();
            view.showMessage("Student updated successfully.");
            clearFields();
            view.setStatus("Student changes saved to database.");
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not update student:\n" + ex.getMessage());
        }
    }

    public void removeStudent() {
        Student selected = view.getSelectedStudent();
        if (selected == null) {
            view.showMessage("Please select a student from the list first.");
            return;
        }
        if (!view.confirm("Confirm Removal", "Delete " + selected.getName() + " from the database?")) return;

        String sql = "DELETE FROM student WHERE student_id = ?";
        try (Connection con = getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, selected.getId());
            int deleted = ps.executeUpdate();
            if (deleted == 0) {
                view.showMessage("Student record was not found in the database.");
                return;
            }
            studentsById.remove(selected.getId());
            showCurrentSemesterStudents();
            view.showMessage("Student deleted successfully.");
            clearFields();
            view.setStatus("Student deletion saved to database.");
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not delete student:\n" + ex.getMessage());
        }
    }

    public void clearFields() {
        view.clearForm();
        captureInput();
    }

    public void flushNow() {
        // Database writes are executed immediately; there is no pending background queue.
    }
}
