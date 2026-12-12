
package scr.View;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;

import scr.Controllers.ManageCoursesController;

import java.awt.*;

public class ManageCourses extends JFrame {

    JTextField codeField = new JTextField(15);
    JTextField nameField = new JTextField(15);
    JTextField creditField = new JTextField(15);
    JTextField semesterField = new JTextField(15);

    JButton addButton = new JButton("Add Course");
    JButton saveButton = new JButton("Save");
    JButton editButton = new JButton("Edit");
    JButton deleteButton = new JButton("Delete");
    JButton cancelButton = new JButton("Cancel");
    JButton backButton = new JButton("Back");

    DefaultTableModel courseModel = new DefaultTableModel(
            new String[]{
                "Course Code",
                "Course Name",
                "Credit Hours",
                "Semester"
            }, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    JTable courseTable = new JTable(courseModel);

    ManageCoursesController controller;

    public ManageCourses() {

        controller = new ManageCoursesController(this);

        setTitle("Manage Courses");
        setSize(900, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        setLayout(new BorderLayout(10, 10));

        // ================= HEADING =================

        JLabel heading = new JLabel(
                "Manage List of Courses Offered",
                SwingConstants.CENTER
        );

        heading.setFont(new Font("Arial", Font.BOLD, 22));

        add(heading, BorderLayout.NORTH);

        // ================= COURSE FORM =================

        JPanel formPanel = new JPanel(new GridBagLayout());

        GridBagConstraints gbc = new GridBagConstraints();

        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(formPanel, gbc, 0, "Course Code:", codeField);
        addRow(formPanel, gbc, 1, "Course Name:", nameField);
        addRow(formPanel, gbc, 2, "Credit Hours:", creditField);
        addRow(formPanel, gbc, 3, "Semester:", semesterField);

        // ================= BUTTONS =================

        JPanel buttonPanel = new JPanel(new FlowLayout());

        buttonPanel.add(addButton);
        buttonPanel.add(saveButton);
        buttonPanel.add(editButton);
        buttonPanel.add(deleteButton);
        buttonPanel.add(cancelButton);
        buttonPanel.add(backButton);

        saveButton.setVisible(false);

        JPanel topPanel = new JPanel(new BorderLayout());

        topPanel.add(formPanel, BorderLayout.CENTER);
        topPanel.add(buttonPanel, BorderLayout.SOUTH);

        // ================= COURSE TABLE =================

        JScrollPane scrollPane = new JScrollPane(courseTable);

        scrollPane.setBorder(
                BorderFactory.createTitledBorder(
                        "Currently Offered Courses"
                )
        );

        JSplitPane splitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                topPanel,
                scrollPane
        );

        splitPane.setResizeWeight(0.55);
        splitPane.setDividerLocation(330);

        add(splitPane, BorderLayout.CENTER);

        // ================= BUTTON ACTIONS =================

        addButton.addActionListener(e -> controller.saveCourse());

        saveButton.addActionListener(e -> controller.saveCourse());

        editButton.addActionListener(e -> controller.editCourse());

        deleteButton.addActionListener(e -> controller.deleteCourse());

        cancelButton.addActionListener(e -> controller.cancelOperation());

        backButton.addActionListener(e -> controller.goBack());

        controller.init();

        setVisible(true);
    }

    // ================= ADD FORM ROW =================

    private void addRow(JPanel panel, GridBagConstraints gbc,
                        int row, String label, JTextField field) {

        gbc.gridx = 0;
        gbc.gridy = row;

        panel.add(new JLabel(label), gbc);

        gbc.gridx = 1;

        panel.add(field, gbc);
    }

    // ================= EDITING MODE =================

    public void setEditingMode(boolean editing) {

        addButton.setVisible(!editing);
        saveButton.setVisible(editing);

        codeField.setEditable(!editing);

        revalidate();
        repaint();
    }

    // ================= GETTERS =================

    public JTextField getCodeField() {
        return codeField;
    }

    public JTextField getNameField() {
        return nameField;
    }

    public JTextField getCreditField() {
        return creditField;
    }

    public JTextField getSemesterField() {
        return semesterField;
    }

    public DefaultTableModel getCourseModel() {
        return courseModel;
    }

    public JTable getCourseTable() {
        return courseTable;
    }

    // ================= CLEAR FIELDS =================

    public void clearFields() {

        codeField.setText("");
        nameField.setText("");
        creditField.setText("");
        semesterField.setText("");
    }
}


// ================= COURSE MODEL CLASS =================

class Course {

    private String course_id;
    private String course_title;
    private int course_credits;
    private int semester;

    public Course(String course_id, String course_title,
                  int course_credits, int semester) {

        this.course_id = course_id;
        this.course_title = course_title;
        this.course_credits = course_credits;
        this.semester = semester;
    }

    // ================= GETTERS =================

    public String getCourse_id() {
        return course_id;
    }

    public String getCourse_title() {
        return course_title;
    }

    public int getCourse_credits() {
        return course_credits;
    }

    public int getSemester() {
        return semester;
    }

    // ================= SETTERS =================

    public void setCourse_id(String course_id) {
        this.course_id = course_id;
    }

    public void setCourse_title(String course_title) {
        this.course_title = course_title;
    }

    public void setCourse_credits(int course_credits) {
        this.course_credits = course_credits;
    }

    public void setSemester(int semester) {
        this.semester = semester;
    }
}
