package scr.View;

import scr.Controllers.TeacherController;
import scr.Controllers.UserSession;
import scr.Model_classes.TeacherModel.TeacherRecord;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class ManageTeachers extends JFrame {

    private final JTextField idField = new JTextField(18);
    private final JTextField nameField = new JTextField(18);
    private final JTextField emailField = new JTextField(18);
    private final JTextField phoneField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final DefaultTableModel teacherModel = new DefaultTableModel(
            new String[]{"Teacher ID", "Name", "Email", "Phone"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable teacherTable = new JTable(teacherModel);
    private final List<TeacherRecord> displayedTeachers = new ArrayList<>();
    private final JLabel statusLabel = new JLabel(" ");
    private final TeacherController controller;

    public ManageTeachers(UserSession session) {
        if (session == null) throw new IllegalArgumentException("An authenticated session is required.");

        setTitle("Manage Teachers");
        setSize(850, 620);
        setMinimumSize(new Dimension(700, 500));
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));
        controller = new TeacherController(this, session);

        JLabel heading = new JLabel("Manage Teachers", SwingConstants.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 24));
        add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 8, 6, 8);
        c.fill = GridBagConstraints.HORIZONTAL;
        addRow(form, c, 0, "Teacher ID:", idField);
        addRow(form, c, 1, "Name:", nameField);
        addRow(form, c, 2, "Email:", emailField);
        addRow(form, c, 3, "Phone:", phoneField);
        addRow(form, c, 4, "Password:", passwordField);

        JPanel buttons = new JPanel(new FlowLayout());
        buttons.add(makeButton("Add", controller::add));
        buttons.add(makeButton("Update", controller::update));
        buttons.add(makeButton("Delete", controller::delete));
        buttons.add(makeButton("Clear", controller::clear));
        buttons.add(makeButton("Refresh", controller::refresh));

        JPanel upper = new JPanel(new BorderLayout());
        upper.add(form, BorderLayout.CENTER);
        upper.add(buttons, BorderLayout.SOUTH);
        teacherTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        teacherTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = teacherTable.getSelectedRow();
                controller.select(row < 0 ? null
                        : displayedTeachers.get(teacherTable.convertRowIndexToModel(row)));
            }
        });

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                upper, new JScrollPane(teacherTable));
        split.setResizeWeight(0.45);
        add(split, BorderLayout.CENTER);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        add(statusLabel, BorderLayout.SOUTH);

        controller.init();
        setVisible(true);
    }

    private static void addRow(JPanel panel, GridBagConstraints c, int row,
                               String label, JComponent field) {
        c.gridy = row;
        c.gridx = 0;
        c.weightx = 0;
        panel.add(new JLabel(label), c);
        c.gridx = 1;
        c.weightx = 1;
        panel.add(field, c);
    }

    private static JButton makeButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> action.run());
        return button;
    }

    public String[] getForm() {
        return new String[]{idField.getText().trim(), nameField.getText().trim(),
                emailField.getText().trim(), phoneField.getText().trim(),
                new String(passwordField.getPassword())};
    }

    public void showTeachers(List<TeacherRecord> teachers) {
        teacherModel.setRowCount(0);
        displayedTeachers.clear();
        displayedTeachers.addAll(teachers);
        for (TeacherRecord teacher : teachers) {
            teacherModel.addRow(new Object[]{teacher.getId(), teacher.getName(),
                    teacher.getEmail(), teacher.getPhone()});
        }
    }

    public void setForm(TeacherRecord teacher) {
        idField.setText(teacher.getId());
        idField.setEditable(false);
        nameField.setText(teacher.getName());
        emailField.setText(teacher.getEmail());
        phoneField.setText(teacher.getPhone());
        passwordField.setText("");
    }

    public void clearForm() {
        idField.setText("");
        idField.setEditable(true);
        nameField.setText("");
        emailField.setText("");
        phoneField.setText("");
        passwordField.setText("");
    }

    public void clearSelection() { teacherTable.clearSelection(); }
    public void setStatus(String status) { statusLabel.setText(status); }
    public void showMessage(String message) { JOptionPane.showMessageDialog(this, message); }
    public void showError(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }
    public boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Confirm",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
}
