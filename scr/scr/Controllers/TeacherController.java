package scr.Controllers;

import scr.Model_classes.TeacherModel;
import scr.Model_classes.TeacherModel.TeacherRecord;
import scr.Model_classes.User_Login.Role;
import scr.View.ManageTeachers;

import javax.swing.JOptionPane;
import java.sql.SQLException;
import java.util.List;

public class TeacherController {

    private final ManageTeachers view;
    private final TeacherModel model = new TeacherModel();
    private final int adminId;
    private TeacherRecord selectedTeacher;

    public TeacherController(ManageTeachers view, UserSession session) {
        if (session == null || !session.hasRole(Role.ADMIN)) {
            throw new IllegalArgumentException("Administrator access is required.");
        }
        this.view = view;
        try {
            adminId = Integer.parseInt(session.getUserId());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("The administrator ID must be numeric.", ex);
        }
    }

    public void init() {
        refresh();
    }

    public void refresh() {
        try {
            view.showTeachers(model.loadAll(adminId));
            view.setStatus("Teachers loaded.");
        } catch (SQLException ex) {
            showDatabaseError("Could not load teachers", ex);
        }
    }

    public void select(TeacherRecord teacher) {
        selectedTeacher = teacher;
        if (teacher != null) {
            view.setForm(teacher);
        }
    }

    public void add() {
        String[] input = view.getForm();
        if (!validate(input, true)) return;
        if (!view.confirm("Add this teacher?")) return;
        try {
            model.insert(input[0], input[1], input[2], input[3], adminId, input[4]);
            refresh();
            view.clearForm();
            selectedTeacher = null;
            view.setStatus("Teacher added.");
        } catch (SQLException ex) {
            showDatabaseError("Could not add teacher", ex);
        }
    }

    public void update() {
        if (selectedTeacher == null) {
            view.showMessage("Select a teacher to update.");
            return;
        }
        String[] input = view.getForm();
        if (!validate(input, false)) return;
        if (!view.confirm("Save changes to this teacher?")) return;
        try {
            if (!model.update(selectedTeacher.getId(), input[1], input[2], input[3],
                    adminId, input[4])) {
                view.showMessage("Teacher record was not found. Refresh and try again.");
                return;
            }
            refresh();
            view.clearForm();
            selectedTeacher = null;
            view.setStatus("Teacher updated.");
        } catch (SQLException ex) {
            showDatabaseError("Could not update teacher", ex);
        }
    }

    public void delete() {
        if (selectedTeacher == null) {
            view.showMessage("Select a teacher to delete.");
            return;
        }
        if (!view.confirm("Delete teacher " + selectedTeacher.getName() + "?")) return;
        try {
            if (!model.delete(selectedTeacher.getId(), adminId)) {
                view.showMessage("Teacher record was not found.");
                return;
            }
            refresh();
            view.clearForm();
            selectedTeacher = null;
            view.setStatus("Teacher deleted.");
        } catch (SQLException ex) {
            showDatabaseError("Could not delete teacher. The teacher may be assigned to a course.", ex);
        }
    }

    public void clear() {
        selectedTeacher = null;
        view.clearForm();
        view.clearSelection();
    }

    private boolean validate(String[] input, boolean requirePassword) {
        if (input[0].isEmpty() || input[1].isEmpty() || input[2].isEmpty()
                || input[3].isEmpty() || (requirePassword && input[4].isEmpty())) {
            view.showMessage("Fill in teacher ID, name, email, phone, and"
                    + (requirePassword ? " password." : " all required fields."));
            return false;
        }
        if (!input[0].matches("[0-9]+")) {
            view.showMessage("Teacher ID must be a whole number greater than 0.");
            return false;
        }
        try {
            long teacherId = Long.parseLong(input[0]);
            if (teacherId <= 0) {
                view.showMessage("Teacher ID must be greater than 0.");
                return false;
            }
        } catch (NumberFormatException ex) {
            view.showMessage("Teacher ID must be a whole number greater than 0.");
            return false;
        }
        if (!input[2].matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            view.showMessage("Enter a valid teacher email address.");
            return false;
        }
        return true;
    }

    private void showDatabaseError(String title, SQLException ex) {
        view.showError(title, ex.getMessage() == null ? ex.toString() : ex.getMessage());
    }
}
