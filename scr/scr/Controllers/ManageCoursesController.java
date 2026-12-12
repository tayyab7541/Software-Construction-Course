
package scr.Controllers;

import javax.swing.*;

import scr.View.DBConnection;
import scr.View.ManageCourses;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ManageCoursesController {

    ManageCourses view;

    String course_id;
    String course_title;
    String course_credits;
    String semester;

    boolean editing = false;
    boolean busy = false;

    public ManageCoursesController(ManageCourses view) {
        this.view = view;
    }

    // ===================== INITIALIZATION =====================

    public void init() {
        loadCourses();
    }

    // ===================== LOAD COURSES =====================

    public void loadCourses() {

        if (busy) return;

        busy = true;

        SwingWorker<List<Object[]>, Void> worker =
                new SwingWorker<List<Object[]>, Void>() {

            @Override
            protected List<Object[]> doInBackground() throws Exception {
                return fetchCourses();
            }

            @Override
            protected void done() {

                try {

                    List<Object[]> courses = get();

                    view.getCourseModel().setRowCount(0);

                    for (Object[] course : courses) {
                        view.getCourseModel().addRow(course);
                    }

                } catch (Exception e) {

                    e.printStackTrace();

                    JOptionPane.showMessageDialog(view,
                            "Courses could not be loaded:\n"
                            + getErrorMessage(e));

                } finally {
                    busy = false;
                }
            }
        };

        worker.execute();
    }

    // ===================== ADD / UPDATE COURSE =====================

    public void saveCourse() {

        if (busy) return;

        captureInput();

        if (!validateInput()) return;

        busy = true;

        SwingWorker<Boolean, Void> worker =
                new SwingWorker<Boolean, Void>() {

            @Override
            protected Boolean doInBackground() throws Exception {

                if (editing) {
                    return updateCourse();
                } else {
                    return insertCourse();
                }
            }

            @Override
            protected void done() {

                try {

                    boolean success = get();

                    if (success) {

                        String message = editing
                                ? "Course updated successfully."
                                : "Course added successfully.";

                        JOptionPane.showMessageDialog(view, message);

                        editing = false;

                        view.clearFields();
                        view.setEditingMode(false);

                        busy = false;
                        loadCourses();

                    } else {

                        JOptionPane.showMessageDialog(view,
                                "No course record was changed.");
                    }

                } catch (Exception e) {

                    e.printStackTrace();

                    JOptionPane.showMessageDialog(view,
                            "Course could not be saved:\n"
                            + getErrorMessage(e));

                } finally {
                    busy = false;
                }
            }
        };

        worker.execute();
    }

    // ===================== EDIT COURSE =====================

    public void editCourse() {

        if (busy) return;

        int row = view.getCourseTable().getSelectedRow();

        if (row == -1) {

            JOptionPane.showMessageDialog(view,
                    "Please select a course to edit.");

            return;
        }

        row = view.getCourseTable().convertRowIndexToModel(row);

        view.getCodeField().setText(
                view.getCourseModel().getValueAt(row, 0).toString());

        view.getNameField().setText(
                view.getCourseModel().getValueAt(row, 1).toString());

        view.getCreditField().setText(
                view.getCourseModel().getValueAt(row, 2).toString());

        view.getSemesterField().setText(
                view.getCourseModel().getValueAt(row, 3).toString());

        editing = true;

        view.setEditingMode(true);
    }

    // ===================== DELETE COURSE =====================

    public void deleteCourse() {

        if (busy) return;

        int row = view.getCourseTable().getSelectedRow();

        if (row == -1) {

            JOptionPane.showMessageDialog(view,
                    "Please select a course to delete.");

            return;
        }

        row = view.getCourseTable().convertRowIndexToModel(row);

        String code = view.getCourseModel()
                .getValueAt(row, 0).toString();

        int choice = JOptionPane.showConfirmDialog(
                view,
                "Are you sure you want to delete this course?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION
        );

        if (choice != JOptionPane.YES_OPTION) return;

        busy = true;

        SwingWorker<Boolean, Void> worker =
                new SwingWorker<Boolean, Void>() {

            @Override
            protected Boolean doInBackground() throws Exception {
                return removeCourse(code);
            }

            @Override
            protected void done() {

                try {

                    if (get()) {

                        JOptionPane.showMessageDialog(view,
                                "Course deleted successfully.");

                        busy = false;
                        loadCourses();

                    } else {

                        JOptionPane.showMessageDialog(view,
                                "No course was deleted.");
                    }

                } catch (Exception e) {

                    e.printStackTrace();

                    JOptionPane.showMessageDialog(view,
                            "Course could not be deleted:\n"
                            + getErrorMessage(e));

                } finally {
                    busy = false;
                }
            }
        };

        worker.execute();
    }

    // ===================== CAPTURE INPUT =====================

    public void captureInput() {

        course_id = view.getCodeField().getText().trim();
        course_title = view.getNameField().getText().trim();
        course_credits = view.getCreditField().getText().trim();
        semester = view.getSemesterField().getText().trim();
    }

    // ===================== VALIDATION =====================

    public boolean validateInput() {

        if (course_id.isEmpty() || course_title.isEmpty()
                || course_credits.isEmpty() || semester.isEmpty()) {

            JOptionPane.showMessageDialog(view,
                    "All fields are required.");

            return false;
        }

        try {

            int hours = Integer.parseInt(course_credits);

            if (hours <= 0) {

                JOptionPane.showMessageDialog(view,
                        "Credit hours must be greater than zero.");

                return false;
            }

        } catch (NumberFormatException e) {

            JOptionPane.showMessageDialog(view,
                    "Credit hours must be a number.");

            return false;
        }

        return true;
    }

    // ===================== CANCEL OPERATION =====================

    public void cancelOperation() {

        if (busy) return;

        editing = false;

        view.clearFields();
        view.setEditingMode(false);
    }

    // ===================== BACK =====================

    public void goBack() {
        view.dispose();
    }

    // ===================== DATABASE CONNECTION =====================

    private Connection getConnection() throws SQLException {

        Connection con = DBConnection.getConnection();

        if (con == null || con.isClosed()) {
            throw new SQLException(
                    "Could not connect to the database.");
        }

        return con;
    }

    // ===================== FETCH COURSES =====================

    private List<Object[]> fetchCourses() throws SQLException {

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

    // ===================== INSERT COURSE =====================

    private boolean insertCourse() throws SQLException {

        String sql = "INSERT INTO course "
                   + "(course_id, course_title, course_credits, semester) "
                   + "VALUES (?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, course_id);
            ps.setString(2, course_title);
            ps.setInt(3, Integer.parseInt(course_credits));
            ps.setString(4, semester);

            return ps.executeUpdate() > 0;
        }
    }

    // ===================== UPDATE COURSE =====================

    private boolean updateCourse() throws SQLException {

        String sql = "UPDATE course SET course_title = ?, "
                   + "course_credits = ?, semester = ? "
                   + "WHERE course_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, course_title);
            ps.setInt(2, Integer.parseInt(course_credits));
            ps.setString(3, semester);
            ps.setString(4, course_id);

            return ps.executeUpdate() > 0;
        }
    }

    // ===================== DELETE COURSE =====================

    private boolean removeCourse(String code) throws SQLException {

        String sql = "DELETE FROM course WHERE course_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, code);

            return ps.executeUpdate() > 0;
        }
    }

    // ===================== ERROR MESSAGE =====================

    private String getErrorMessage(Exception e) {

        Throwable cause = e.getCause();

        if (cause != null && cause.getMessage() != null) {
            return cause.getMessage();
        }

        return e.getMessage();
    }
}
