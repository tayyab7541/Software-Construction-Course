package scr.View;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import scr.Controllers.ManageCoursesController;
import scr.Controllers.UserSession;
import scr.Model_classes.ManageCoursesModel.TeacherOption;
import java.awt.*;
import java.util.List;

public class ManageCourses extends JFrame {

    JTextField codeField = new JTextField(15);
    JTextField nameField = new JTextField(15);
    JTextField creditField = new JTextField(15);
    JTextField semesterField = new JTextField(15);
    JComboBox<TeacherOption> teacherBox = new JComboBox<>();

    JButton addButton = new JButton("Add Course");
    JButton saveButton = new JButton("Save");
    JButton editButton = new JButton("Edit");
    JButton deleteButton = new JButton("Delete");
    JButton cancelButton = new JButton("Cancel");

    DefaultTableModel courseModel = new DefaultTableModel(
            new String[]{"Course Code", "Course Name",
                "Credit Hours", "Semester", "Teacher ID"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    JTable courseTable = new JTable(courseModel);
    private ManageCoursesController controller;

    public ManageCourses(UserSession session) {
        if (session == null) {
            throw new IllegalArgumentException("An authenticated session is required.");
        }
        controller = new ManageCoursesController(this, session);

        setTitle("Manage Courses");
        setSize(900, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JLabel heading = new JLabel(
                "Manage List of Courses Offered",
                SwingConstants.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 22));
        add(heading, BorderLayout.NORTH);

        JPanel formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(formPanel, gbc, 0, "Course Code:", codeField);
        addRow(formPanel, gbc, 1, "Course Name:", nameField);
        addRow(formPanel, gbc, 2, "Credit Hours:", creditField);
        addRow(formPanel, gbc, 3, "Semester:", semesterField);
        addRow(formPanel, gbc, 4, "Teacher:", teacherBox);

        JPanel buttonPanel = new JPanel(new FlowLayout());
        buttonPanel.add(addButton);
        buttonPanel.add(saveButton);
        buttonPanel.add(editButton);
        buttonPanel.add(deleteButton);
        buttonPanel.add(cancelButton);
        saveButton.setVisible(false);

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(formPanel, BorderLayout.CENTER);
        topPanel.add(buttonPanel, BorderLayout.SOUTH);

        JScrollPane scrollPane = new JScrollPane(courseTable);
        scrollPane.setBorder(BorderFactory.createTitledBorder(
                "Currently Offered Courses"));

        JSplitPane splitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT, topPanel, scrollPane);
        splitPane.setResizeWeight(0.55);
        splitPane.setDividerLocation(330);
        add(splitPane, BorderLayout.CENTER);

        addButton.addActionListener(e -> controller.saveCourse());
        saveButton.addActionListener(e -> controller.saveCourse());
        editButton.addActionListener(e -> controller.editCourse());
        deleteButton.addActionListener(e -> controller.deleteCourse());
        cancelButton.addActionListener(e -> controller.cancelOperation());

        controller.init();
        setVisible(true);
    }

    private void addRow(JPanel panel, GridBagConstraints gbc,
                        int row, String label, Component field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        panel.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        panel.add(field, gbc);
    }

    public void setEditingMode(boolean editing) {
        addButton.setVisible(!editing);
        saveButton.setVisible(editing);
        codeField.setEditable(!editing);
        revalidate();
        repaint();
    }

    public JTextField getCodeField() { return codeField; }
    public JTextField getNameField() { return nameField; }
    public JTextField getCreditField() { return creditField; }
    public JTextField getSemesterField() { return semesterField; }
    public JComboBox<TeacherOption> getTeacherBox() { return teacherBox; }
    public DefaultTableModel getCourseModel() { return courseModel; }
    public JTable getCourseTable() { return courseTable; }

    public void setTeachers(List<TeacherOption> teachers) {
        teacherBox.removeAllItems();
        teacherBox.addItem(null);
        for (TeacherOption teacher : teachers) {
            teacherBox.addItem(teacher);
        }
        teacherBox.setSelectedIndex(0);
        teacherBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                setText(value == null ? "-- Select Teacher --" : value.toString());
                return this;
            }
        });
    }

    public void selectTeacher(String teacherId) {
        teacherBox.setSelectedIndex(0);
        for (int i = 1; i < teacherBox.getItemCount(); i++) {
            TeacherOption teacher = teacherBox.getItemAt(i);
            if (teacher.getId().equals(teacherId)) {
                teacherBox.setSelectedIndex(i);
                return;
            }
        }
    }

    public void clearFields() {
        codeField.setText("");
        nameField.setText("");
        creditField.setText("");
        semesterField.setText("");
        teacherBox.setSelectedIndex(0);
    }
}
