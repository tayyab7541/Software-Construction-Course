package scr.Controllers;

import javax.swing.*;
import scr.View.ManageCourses;
import scr.Model_classes.ManageCoursesModel;
import scr.Model_classes.ManageCoursesModel.TeacherOption;
import scr.Model_classes.User_Login.Role;
import java.util.List;

public class ManageCoursesController {

    private ManageCourses view;
    private ManageCoursesModel model;
    private final int adminId;

    private String course_id;
    private String course_title;
    private String course_credits;
    private String semester;
    private String teacherId;

    private boolean editing = false;
    private boolean busy = false;

    public ManageCoursesController(ManageCourses view, UserSession session) {
        if (session == null || !session.hasRole(Role.ADMIN)) {
            throw new IllegalArgumentException("Administrator access is required.");
        }
        this.view = view;
        this.model = new ManageCoursesModel();
        try {
            this.adminId = Integer.parseInt(session.getUserId());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("The administrator ID must be numeric.", ex);
        }
    }

    public void init() {
        loadCourses();
        loadTeachers();
    }

    private void loadTeachers() {
        SwingWorker<List<TeacherOption>, Void> worker =
                new SwingWorker<List<TeacherOption>, Void>() {
            @Override
            protected List<TeacherOption> doInBackground() throws Exception {
                return model.fetchTeachers();
            }

            @Override
            protected void done() {
                try {
                    view.setTeachers(get());
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(view,
                            "Teachers could not be loaded:\n" + getErrorMessage(e));
                }
            }
        };
        worker.execute();
    }

    // Loads the courses from the Model and displays them in the View.
    public void loadCourses() {
        if (busy) return;
        busy = true;

        SwingWorker<List<Object[]>, Void> worker =
                new SwingWorker<List<Object[]>, Void>() {
            @Override
            protected List<Object[]> doInBackground() throws Exception {
                return model.fetchCourses();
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
                            "Courses could not be loaded:\n" + getErrorMessage(e));
                } finally {
                    busy = false;
                }
            }
        };
        worker.execute();
    }

    // Reads the form, validates it, and asks the Model to insert or update.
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
                    return model.updateCourse(course_id, course_title,
                            Integer.parseInt(course_credits), semester, teacherId);
                } else {
                    return model.insertCourse(course_id, course_title,
                            Integer.parseInt(course_credits), semester, adminId, teacherId);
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
                            "Course could not be saved:\n" + getErrorMessage(e));
                } finally {
                    busy = false;
                }
            }
        };
        worker.execute();
    }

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
        Object selectedTeacherId = view.getCourseModel().getValueAt(row, 4);
        view.selectTeacher(selectedTeacherId == null ? "" : selectedTeacherId.toString());

        editing = true;
        view.setEditingMode(true);
    }

    public void deleteCourse() {
        if (busy) return;

        int row = view.getCourseTable().getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(view,
                    "Please select a course to delete.");
            return;
        }

        row = view.getCourseTable().convertRowIndexToModel(row);
        String code = view.getCourseModel().getValueAt(row, 0).toString();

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
                return model.removeCourse(code);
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
                            "Course could not be deleted:\n" + getErrorMessage(e));
                } finally {
                    busy = false;
                }
            }
        };
        worker.execute();
    }

    private void captureInput() {
        course_id = view.getCodeField().getText().trim();
        course_title = view.getNameField().getText().trim();
        course_credits = view.getCreditField().getText().trim();
        semester = view.getSemesterField().getText().trim();
        TeacherOption selectedTeacher = (TeacherOption) view.getTeacherBox().getSelectedItem();
        teacherId = selectedTeacher == null ? "" : selectedTeacher.getId();
    }

    private boolean validateInput() {
        if (course_id.isEmpty() || course_title.isEmpty()
                || course_credits.isEmpty() || semester.isEmpty() || teacherId.isEmpty()) {
            JOptionPane.showMessageDialog(view,
                    "All fields are required, including the teacher.");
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

    public void cancelOperation() {
        if (busy) return;
        editing = false;
        view.clearFields();
        view.setEditingMode(false);
    }

    public void goBack() {
        view.dispose();
    }

    private String getErrorMessage(Exception e) {
        Throwable cause = e.getCause();
        if (cause != null && cause.getMessage() != null) {
            return cause.getMessage();
        }
        return e.getMessage();
    }
}
