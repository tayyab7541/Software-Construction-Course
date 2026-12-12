package scr.View;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

import scr.Controllers.StudentController;
import scr.Model_classes.Student;

import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.ParseException;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

public class Manage_student extends JFrame {

    private static final String[] ORDINAL_SUFFIX =
        {"th", "st", "nd", "rd", "th", "th", "th", "th", "th", "th"};

    private final DefaultListModel<Student> studentModel = new DefaultListModel<>();
    private final JList<Student> studentList = new JList<>(studentModel);

    private final JTextField idField = new JTextField(20);
    private final JTextField nameField = new JTextField(20);
    private final JTextField emailField = new JTextField(20);
    private final JTextField newDepartmentField = new JTextField(20);

    // One model per dropdown, created once and refilled in place when the lists change.
    private final DefaultComboBoxModel<String> viewSemesterModel = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<String> formSemesterModel = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<String> departmentModel = new DefaultComboBoxModel<>();
    private final JComboBox<String> semesterBox = new JComboBox<>(viewSemesterModel);
    private final JComboBox<String> formSemesterBox = new JComboBox<>(formSemesterModel);
    private final JComboBox<String> departmentBox = new JComboBox<>(departmentModel);

    private final JSpinner maxSemesterSpinner = new JSpinner(new SpinnerNumberModel(
        StudentController.DEFAULT_MAX_SEMESTERS,
        StudentController.MIN_SEMESTERS,
        StudentController.MAX_SEMESTERS_LIMIT, 1));

    private final JLabel statusLabel = new JLabel(" ");
    private boolean updatingSemesters = false;
    private boolean updatingDepartments = false;
    private final StudentController controller;

    public Manage_student() {
        setTitle("Manage Department Students");
        setSize(1000, 800);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Fill the semester lists and show every entry without a scrollbar.
        fillSemesterModel(viewSemesterModel, StudentController.DEFAULT_MAX_SEMESTERS);
        fillSemesterModel(formSemesterModel, StudentController.DEFAULT_MAX_SEMESTERS);
        semesterBox.setSelectedIndex(0);
        formSemesterBox.setSelectedIndex(0);
        semesterBox.setMaximumRowCount(StudentController.MAX_SEMESTERS_LIMIT);
        formSemesterBox.setMaximumRowCount(StudentController.MAX_SEMESTERS_LIMIT);
        semesterBox.setEnabled(true);
        formSemesterBox.setEnabled(true);

        // Only the placeholder at first; the controller loads the real list from the database.
        fillDepartmentModel(Collections.<String>emptyList());
        departmentBox.setSelectedIndex(0);
        departmentBox.setMaximumRowCount(15);

        controller = new StudentController(this);

        JLabel heading = new JLabel("Manage Department Students", JLabel.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 24));
        add(heading, BorderLayout.NORTH);

        JPanel mainPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(7, 10, 7, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JPanel adminPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        adminPanel.add(maxSemesterSpinner);
        adminPanel.add(makeButton("Apply", controller::applyMaxSemesters));
        addRow(mainPanel, gbc, 0, "Max Semesters:", adminPanel);

        JPanel deptAdminPanel = new JPanel(new BorderLayout(5, 0));
        deptAdminPanel.add(newDepartmentField, BorderLayout.CENTER);
        JPanel deptButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        deptButtons.add(makeButton("Add Department", controller::addDepartment));
        deptButtons.add(makeButton("Remove Department...", controller::removeDepartment));
        deptAdminPanel.add(deptButtons, BorderLayout.EAST);
        addRow(mainPanel, gbc, 1, "Manage Departments:", deptAdminPanel);

        addRow(mainPanel, gbc, 2, "Select Semester:", semesterBox);

        JLabel listLabel = new JLabel("Enrolled Students:");
        listLabel.setFont(new Font("Arial", Font.BOLD, 16));
        addFullWidth(mainPanel, gbc, 3, listLabel, 0, GridBagConstraints.HORIZONTAL);

        studentList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        addFullWidth(mainPanel, gbc, 4, new JScrollPane(studentList), 1, GridBagConstraints.BOTH);

        JLabel detailsLabel = new JLabel("Student Details:");
        detailsLabel.setFont(new Font("Arial", Font.BOLD, 16));
        addFullWidth(mainPanel, gbc, 5, detailsLabel, 0, GridBagConstraints.HORIZONTAL);

        addRow(mainPanel, gbc, 6, "Student ID (10 digits):", idField);
        addRow(mainPanel, gbc, 7, "Student Name:", nameField);
        addRow(mainPanel, gbc, 8, "Student Email:", emailField);
        addRow(mainPanel, gbc, 9, "Department:", departmentBox);
        addRow(mainPanel, gbc, 10, "Student's Semester:", formSemesterBox);

        JPanel buttonPanel = new JPanel(new FlowLayout());
      buttonPanel.add(makeButton("Back to Dashboard",()->{this.dispose();}));  
      buttonPanel.add(makeButton("Add Student", controller::addStudent));
        buttonPanel.add(makeButton("Update Student", controller::updateStudent));
        buttonPanel.add(makeButton("Remove Student", controller::removeStudent));
        buttonPanel.add(makeButton("Clear Fields", controller::clearFields));
        addFullWidth(mainPanel, gbc, 11, buttonPanel, 0, GridBagConstraints.HORIZONTAL);
        add(mainPanel, BorderLayout.CENTER);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        add(statusLabel, BorderLayout.SOUTH);

        installInputFilters();
        attachInputListeners();
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { controller.flushNow(); }
        });

        if (controller.authenticate()) {
            controller.init();
            setVisible(true);
        } else {
            dispose();
        }
    }

    private void installInputFilters() {
        ((AbstractDocument) idField.getDocument()).setDocumentFilter(
            new InputFilter("[0-9]*", StudentController.ID_LENGTH));
        ((AbstractDocument) nameField.getDocument()).setDocumentFilter(
            new InputFilter("[A-Za-z ]*", StudentController.NAME_MAX_LENGTH));
        ((AbstractDocument) newDepartmentField.getDocument()).setDocumentFilter(
            new InputFilter("[A-Za-z ]*", StudentController.DEPARTMENT_MAX_LENGTH));
    }

    private static class InputFilter extends DocumentFilter {
        private final Pattern allowed;
        private final int maxLength;

        InputFilter(String regex, int maxLength) {
            this.allowed = Pattern.compile(regex);
            this.maxLength = maxLength;
        }

        @Override public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr)
                throws BadLocationException {
            replace(fb, offset, 0, text, attr);
        }

        @Override public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attr)
                throws BadLocationException {
            if (text == null) {
                super.replace(fb, offset, length, text, attr);
                return;
            }
            int newLength = fb.getDocument().getLength() - length + text.length();
            if (newLength <= maxLength && allowed.matcher(text).matches()) {
                super.replace(fb, offset, length, text, attr);
            }
        }
    }

    private void attachInputListeners() {
        DocumentListener watcher = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { controller.captureInput(); }
            @Override public void removeUpdate(DocumentEvent e) { controller.captureInput(); }
            @Override public void changedUpdate(DocumentEvent e) { controller.captureInput(); }
        };
        idField.getDocument().addDocumentListener(watcher);
        nameField.getDocument().addDocumentListener(watcher);
        emailField.getDocument().addDocumentListener(watcher);

        departmentBox.addActionListener(e -> {
            if (!updatingDepartments) controller.captureInput();
        });
        formSemesterBox.addActionListener(e -> {
            if (!updatingSemesters) controller.captureInput();
        });
        semesterBox.addActionListener(e -> {
            if (!updatingSemesters) controller.onViewSemesterChanged();
        });
        studentList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) controller.onStudentSelected(studentList.getSelectedValue());
        });
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridy = row;
        gbc.gridwidth = 1;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.weightx = 0;
        panel.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(field, gbc);
    }

    private void addFullWidth(JPanel panel, GridBagConstraints gbc, int row,
                              JComponent comp, double weightY, int fill) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        gbc.weighty = weightY;
        gbc.fill = fill;
        panel.add(comp, gbc);
    }

    private JButton makeButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> action.run());
        return button;
    }

    public static String semesterLabel(int n) {
        int mod100 = n % 100;
        String suffix = (mod100 >= 11 && mod100 <= 13) ? "th" : ORDINAL_SUFFIX[n % 10];
        return n + suffix + " Semester";
    }

    /** Clears the model and refills it with "1st Semester" ... "count-th Semester". */
    private static void fillSemesterModel(DefaultComboBoxModel<String> model, int count) {
        model.removeAllElements();
        for (int i = 1; i <= count; i++) model.addElement(semesterLabel(i));
    }

    /** Clears the department model and refills it: placeholder first, then the given names. */
    private void fillDepartmentModel(List<String> names) {
        departmentModel.removeAllElements();
        departmentModel.addElement(StudentController.DEPARTMENT_PLACEHOLDER);
        for (String name : names) departmentModel.addElement(name);
    }

    public void setSemesterCount(int count) {
        count = Math.max(StudentController.MIN_SEMESTERS,
                Math.min(count, StudentController.MAX_SEMESTERS_LIMIT));

        int viewIndex = Math.max(semesterBox.getSelectedIndex(), 0);
        int formIndex = Math.max(formSemesterBox.getSelectedIndex(), 0);

        updatingSemesters = true;
        try {
            // Refill the existing models in place so both dropdowns refresh immediately.
            fillSemesterModel(viewSemesterModel, count);
            fillSemesterModel(formSemesterModel, count);
            semesterBox.setSelectedIndex(Math.min(viewIndex, count - 1));
            formSemesterBox.setSelectedIndex(Math.min(formIndex, count - 1));
            semesterBox.setEnabled(true);
            formSemesterBox.setEnabled(true);
        } finally {
            updatingSemesters = false;
        }
        semesterBox.revalidate();
        semesterBox.repaint();
        formSemesterBox.revalidate();
        formSemesterBox.repaint();
    }

    /** Replaces the department choices, keeping the current selection if it still exists. */
    public void setDepartments(List<String> names) {
        Object previous = departmentBox.getSelectedItem();
        updatingDepartments = true;
        try {
            fillDepartmentModel(names);
            if (previous != null && !StudentController.DEPARTMENT_PLACEHOLDER.equals(previous)
                    && names.contains(previous)) {
                departmentBox.setSelectedItem(previous);
            } else {
                departmentBox.setSelectedIndex(0);
            }
        } finally {
            updatingDepartments = false;
        }
        departmentBox.revalidate();
        departmentBox.repaint();
    }

    // Getters used by the Controller
    public String getIdInput() { return idField.getText().trim(); }
    public String getNameInput() { return nameField.getText().trim(); }
    public String getEmailInput() { return emailField.getText().trim(); }
    public String getNewDepartmentInput() { return newDepartmentField.getText().trim(); }
    public String getSelectedDepartment() { return (String) departmentBox.getSelectedItem(); }
    public int getSelectedDepartmentIndex() { return departmentBox.getSelectedIndex(); }
    public Student getSelectedStudent() { return studentList.getSelectedValue(); }
    public int getViewSemesterNumber() { return Math.max(semesterBox.getSelectedIndex() + 1, 1); }
    public int getFormSemesterNumber() { return Math.max(formSemesterBox.getSelectedIndex() + 1, 1); }

    public int getMaxSemesterInput() {
        try { maxSemesterSpinner.commitEdit(); }
        catch (ParseException ignored) { }
        return (Integer) maxSemesterSpinner.getValue();
    }

    public void setMaxSemesterSpinner(int value) { maxSemesterSpinner.setValue(value); }

    public void showStudents(List<Student> students) {
        studentModel.clear();
        for (Student s : students) studentModel.addElement(s);
    }

    public void setFormData(Student s) {
        idField.setText(s.getId());
        nameField.setText(s.getName());
        emailField.setText(s.getEmail());
        departmentBox.setSelectedItem(s.getDepartment());
        formSemesterBox.setSelectedIndex(Math.min(Math.max(s.getSemester(), 1), formSemesterBox.getItemCount()) - 1);
    }

    public void clearForm() {
        studentList.clearSelection();
        idField.setText("");
        nameField.setText("");
        emailField.setText("");
        departmentBox.setSelectedIndex(0);
        if (formSemesterBox.getItemCount() > 0)
            formSemesterBox.setSelectedIndex(Math.max(semesterBox.getSelectedIndex(), 0));
    }

    public void clearNewDepartmentInput() { newDepartmentField.setText(""); }

    public void setStatus(String text) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(text));
    }

    public void showMessage(String msg) { JOptionPane.showMessageDialog(this, msg); }
    public void showError(String title, String msg) {
        JOptionPane.showMessageDialog(this, msg, title, JOptionPane.ERROR_MESSAGE);
    }
    public boolean confirm(String title, String msg) {
        return JOptionPane.showConfirmDialog(this, msg, title,
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    public char[] askSecretWord(String prompt) {
        JPasswordField field = new JPasswordField(15);
        int result = JOptionPane.showConfirmDialog(this, new Object[]{prompt, field},
                "Admin Authentication", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        return result == JOptionPane.OK_OPTION ? field.getPassword() : null;
    }

    /** Shows a dropdown of the given departments; returns the chosen one, or null if cancelled. */
    public String askDepartmentToRemove(List<String> options) {
        JComboBox<String> box = new JComboBox<>(options.toArray(new String[0]));
        int result = JOptionPane.showConfirmDialog(this,
                new Object[]{"Select the department to remove:", box},
                "Remove Department", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        return result == JOptionPane.OK_OPTION ? (String) box.getSelectedItem() : null;
    }

    public void focusIdField() { idField.requestFocusInWindow(); }
    public void focusNameField() { nameField.requestFocusInWindow(); }
    public void focusEmailField() { emailField.requestFocusInWindow(); }
    public void focusNewDepartmentField() { newDepartmentField.requestFocusInWindow(); }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Manage_student::new);
    }
}