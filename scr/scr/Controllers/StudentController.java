package scr.Controllers;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import javax.swing.SwingUtilities;

import scr.View.Manage_student;
import scr.Model_classes.Student;

public class StudentController {

    public static final int MIN_SEMESTERS = 1;
    public static final int MAX_SEMESTERS_LIMIT = 20;
    public static final int DEFAULT_MAX_SEMESTERS = 8;   // used only until the admin saves a value
    public static final int ID_LENGTH = 10;
    public static final int NAME_MAX_LENGTH = 50;
    public static final int DEPARTMENT_MAX_LENGTH = 50;

    public static final String DEPARTMENT_PLACEHOLDER = "-- Select Department --";
    public static final String GRADUATED = "Graduated";

    // Used only to fill the Department table the first time, when it is empty.
    public static final String[] DEFAULT_DEPARTMENTS = {
        GRADUATED, "Computer Science", "Physics", "Mathematics", "Chemistry",
        "Biotechnology", "Electronics", "Environmental Sciences", "Economics",
        "Management Sciences"
    };

    private static final int MAX_AUTH_ATTEMPTS = 3;
    private static final Pattern ID_PATTERN = Pattern.compile("[0-9]{10}");
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z]+( [A-Za-z]+)*");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final Manage_student view;
    private final Map<String, Student> studentsById = new HashMap<>();
    private final List<String> departments = new ArrayList<>();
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

    // -------------------- ADMIN AUTHENTICATION --------------------

    public boolean authenticate() {
        for (int attempt = 1; attempt <= MAX_AUTH_ATTEMPTS; attempt++) {
            char[] secret = view.askSecretWord(attempt == 1
                    ? "Enter your admin secret code:"
                    : "Incorrect secret code. Attempt " + attempt + " of " + MAX_AUTH_ATTEMPTS
                      + ".\nEnter your admin secret code:");
            if (secret == null) return false;

            Student.AdminInfo admin;
            try {
                admin = Student.authenticateAdmin(new String(secret));
            } catch (SQLException ex) {
                view.showError("Database Connection Error",
                        "Could not verify admin credentials. Check MySQL and DB settings.\n" + ex.getMessage());
                return false;
            } finally {
                java.util.Arrays.fill(secret, '\0');
            }

            if (admin != null) {
                loggedInAdminId = admin.getId();
                loggedInAdminName = admin.getName();
                loggedInAdminRole = admin.getRole();
                view.showMessage("Welcome " + loggedInAdminName + " (" + loggedInAdminRole + ").");
                return true;
            }
        }
        view.showError("Access Denied", "Incorrect secret code. Too many failed attempts.");
        return false;
    }

    // Retina hardware is not connected. This remains a clearly marked demo step.
    private boolean verifyRetinaScan() {
        return true;
    }

    // -------------------- STARTUP / INPUT --------------------

    public void init() {
        try {
            // The maximum semester count is read from the database, so a saved change survives
            // closing and reopening the screen. The default is used only if nothing was saved yet.
            maxSemesters = loadSavedMaxSemesters();
            view.setSemesterCount(maxSemesters);
            view.setMaxSemesterSpinner(maxSemesters);
            loadStudents();
            loadDepartmentsFromDatabase();
            view.setDepartments(departments);
            viewSemester = view.getViewSemesterNumber();
            showCurrentSemesterStudents();
            view.setStatus("Connected to database. Logged in as " + loggedInAdminName + ".");
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not initialize application:\n" + ex.getMessage());
            view.setStatus("Database initialization failed.");
        }
        captureInput();
    }

    /** Saved maximum semesters from the database, kept inside the allowed range; default if none saved. */
    private int loadSavedMaxSemesters() throws SQLException {
        Integer saved = Student.loadMaxSemesters();
        if (saved == null) return DEFAULT_MAX_SEMESTERS;
        return Math.max(MIN_SEMESTERS, Math.min(saved, MAX_SEMESTERS_LIMIT));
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

    // -------------------- MAX SEMESTER POLICY (SAVED IN THE DATABASE) --------------------

    public void applyMaxSemesters() {
        int requested = view.getMaxSemesterInput();

        if (requested < MIN_SEMESTERS || requested > MAX_SEMESTERS_LIMIT) {
            view.showError("Invalid Semester Count", "Semesters must be between 1 and 20.");
            view.setMaxSemesterSpinner(maxSemesters);
            return;
        }

        int highestUsed = 0;
        for (Student student : studentsById.values()) {
            highestUsed = Math.max(highestUsed, student.getSemester());
        }

        if (requested < highestUsed) {
            view.showError("Cannot Reduce Semesters",
                    "Students are enrolled in " + Manage_student.semesterLabel(highestUsed) + ".");
            view.setMaxSemesterSpinner(maxSemesters);
            return;
        }

        if (requested == maxSemesters) {
            view.showMessage("Maximum semesters is already " + maxSemesters + ".");
            return;
        }

        if (!view.confirm("Confirm Policy Change",
                "Change maximum semesters from " + maxSemesters + " to " + requested + "?")) {
            view.setMaxSemesterSpinner(maxSemesters);
            return;
        }

        // Save first: if the database write fails, nothing changes on the screen.
        try {
            Student.saveMaxSemesters(requested);
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not save the maximum semesters:\n" + ex.getMessage());
            view.setMaxSemesterSpinner(maxSemesters);
            return;
        }

        maxSemesters = requested;
        view.setSemesterCount(maxSemesters);
        viewSemester = view.getViewSemesterNumber();
        showCurrentSemesterStudents();
        clearFields();
        view.setStatus("Maximum semesters saved to database: " + maxSemesters + ".");
        view.showMessage("Maximum semesters changed to " + maxSemesters + " and saved.");
    }

    // -------------------- DEPARTMENT LIST (STORED IN Department TABLE) --------------------

    /**
     * Loads the department names from the Department table. If the table is empty it is filled
     * with the defaults. "Graduated" and any department already used by a loaded student are
     * added to the table when missing.
     */
    private void loadDepartmentsFromDatabase() throws SQLException {
        departments.clear();
        departments.addAll(Student.loadDepartments());

        if (departments.isEmpty()) {
            for (String name : DEFAULT_DEPARTMENTS) ensureDepartment(name);
        }
        ensureDepartment(GRADUATED);

        for (Student student : studentsById.values()) {
            String dept = student.getDepartment();
            if (dept != null && !dept.trim().isEmpty()) ensureDepartment(dept);
        }
    }

    /** Inserts the department into the table and list if it is not already there. */
    private void ensureDepartment(String name) throws SQLException {
        if (!containsDepartment(name)) {
            Student.insertDepartment(name);
            departments.add(name);
        }
    }

    private boolean containsDepartment(String name) {
        for (String d : departments) {
            if (d.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    public void addDepartment() {
        String name = view.getNewDepartmentInput().replaceAll("\\s+", " ").trim();

        if (name.isEmpty()) {
            view.showMessage("Please enter a department name.");
            view.focusNewDepartmentField();
            return;
        }
        if (name.length() > DEPARTMENT_MAX_LENGTH || !NAME_PATTERN.matcher(name).matches()) {
            view.showError("Invalid Department Name",
                    "Department name can contain letters and spaces only (max "
                    + DEPARTMENT_MAX_LENGTH + " characters).");
            view.focusNewDepartmentField();
            return;
        }
        if (name.equalsIgnoreCase(DEPARTMENT_PLACEHOLDER) || containsDepartment(name)) {
            view.showMessage("This department already exists.");
            return;
        }
        if (!view.confirm("Confirm Department", "Add department \"" + name + "\"?")) return;

        try {
            Student.insertDepartment(name);
            departments.add(name);
            view.setDepartments(departments);
            view.clearNewDepartmentInput();
            captureInput();
            view.setStatus("Department \"" + name + "\" saved to database.");
            view.showMessage("Department added successfully.");
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not add department:\n" + ex.getMessage());
        }
    }

    public void removeDepartment() {
        List<String> removable = new ArrayList<>();
        for (String d : departments) {
            if (!d.equalsIgnoreCase(GRADUATED)) removable.add(d);
        }
        if (removable.isEmpty()) {
            view.showMessage("There are no departments that can be removed.");
            return;
        }

        String chosen = view.askDepartmentToRemove(removable);
        if (chosen == null) return;

        try {
            int inUse = Student.countStudentsInDepartment(chosen);
            if (inUse > 0) {
                view.showError("Cannot Remove Department",
                        inUse + " student(s) are assigned to \"" + chosen + "\".\n"
                        + "Move or remove those students first.");
                return;
            }
            if (!view.confirm("Confirm Removal", "Remove department \"" + chosen + "\"?")) return;

            if (!Student.deleteDepartment(chosen)) {
                view.showMessage("Department was not found in the database.");
                return;
            }
            departments.remove(chosen);
            view.setDepartments(departments);
            captureInput();
            view.setStatus("Department \"" + chosen + "\" removed from database.");
            view.showMessage("Department removed successfully.");
        } catch (SQLException ex) {
            view.showError("Database Error", "Could not remove department:\n" + ex.getMessage());
        }
    }

    // -------------------- STUDENT OPERATIONS --------------------

    private void loadStudents() throws SQLException {
        studentsById.clear();
        for (Student s : Student.loadAll(loggedInAdminId)) {
            studentsById.put(s.getId(), s);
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

        Student student = new Student(studentId, studentName, studentEmail,
                selectedDepartment, selectedSemester, loggedInAdminId);
        try {
            student.insert();
            studentsById.put(student.getId(), student);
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
        try {
            boolean updated = selected.update(studentId, studentName, studentEmail,
                    selectedDepartment, selectedSemester);
            if (!updated) {
                view.showMessage("No student record was updated. Refresh and try again.");
                return;
            }
            studentsById.remove(oldId);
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

        try {
            if (!selected.delete()) {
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