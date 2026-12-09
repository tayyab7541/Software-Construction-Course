
package scr;
import javax.swing.*;
import java.awt.*;

public class MainDashboard extends JFrame {

    private JTextField studentIdField = new JTextField("S-001", 12);
    private JTextField teacherIdField = new JTextField("T-001", 12);
    private JTextField courseIdField = new JTextField("CS101", 12);

    public MainDashboard() {

        setTitle("Academic Management System - Dashboard");
        setSize(850, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(15, 15));

        // ================= HEADER =================

        JLabel heading = new JLabel(
                "Academic Management System",
                SwingConstants.CENTER
        );

        heading.setFont(new Font("Arial", Font.BOLD, 26));
        add(heading, BorderLayout.NORTH);

        // ================= USER DETAILS =================

        JPanel detailsPanel = new JPanel(new GridLayout(3, 2, 10, 10));

        detailsPanel.setBorder(
                BorderFactory.createTitledBorder("User Details")
        );

        detailsPanel.add(new JLabel("Student ID:"));
        detailsPanel.add(studentIdField);

        detailsPanel.add(new JLabel("Teacher ID:"));
        detailsPanel.add(teacherIdField);

        detailsPanel.add(new JLabel("Course ID:"));
        detailsPanel.add(courseIdField);

        // ================= NAVIGATION BUTTONS =================

        JPanel navigationPanel = new JPanel(new GridLayout(3, 2, 15, 15));

        navigationPanel.setBorder(
                BorderFactory.createTitledBorder("System Modules")
        );

        JButton academicButton = new JButton("Academic Records");
        JButton studentsButton = new JButton("Manage Students");
        JButton coursesButton = new JButton("Manage Courses");
        JButton feedbackButton = new JButton("Provide Feedback");
        JButton materialButton = new JButton("Upload Course Material");
        JButton assignmentButton = new JButton("Upload Assignment");

        navigationPanel.add(academicButton);
        navigationPanel.add(studentsButton);
        navigationPanel.add(coursesButton);
        navigationPanel.add(feedbackButton);
        navigationPanel.add(materialButton);
        navigationPanel.add(assignmentButton);

        // ================= CENTER PANEL =================

        JPanel centerPanel = new JPanel(new BorderLayout(15, 15));

        centerPanel.setBorder(
                BorderFactory.createEmptyBorder(20, 30, 20, 30)
        );

        centerPanel.add(detailsPanel, BorderLayout.NORTH);
        centerPanel.add(navigationPanel, BorderLayout.CENTER);

        add(centerPanel, BorderLayout.CENTER);

        // ================= NAVIGATION EVENTS =================

        academicButton.addActionListener(e -> {
            String studentId = studentIdField.getText().trim();

            if (studentId.isEmpty()) {
                showError("Please enter Student ID.");
                return;
            }

            AcademicRecords screen = new AcademicRecords(studentId);
            screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        });

        studentsButton.addActionListener(e -> {
            Manage_student screen = new Manage_student();
            screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        });

        coursesButton.addActionListener(e -> {
            ManageCourses screen = new ManageCourses();
            screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        });

        feedbackButton.addActionListener(e -> {
            String teacherId = teacherIdField.getText().trim();

            if (teacherId.isEmpty()) {
                showError("Please enter Teacher ID.");
                return;
            }

            ProvideFeedback screen = new ProvideFeedback(teacherId);
            screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        });

        materialButton.addActionListener(e -> {
            String teacherId = teacherIdField.getText().trim();

            if (teacherId.isEmpty()) {
                showError("Please enter Teacher ID.");
                return;
            }

            TeacherUploads screen = new TeacherUploads(teacherId);
            screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        });

        assignmentButton.addActionListener(e -> {
            String studentId = studentIdField.getText().trim();
            String courseId = courseIdField.getText().trim();

            if (studentId.isEmpty() || courseId.isEmpty()) {
                showError("Please enter Student ID and Course ID.");
                return;
            }

            UploadAssignment screen =
                    new UploadAssignment(studentId, courseId);

            screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        });

        setVisible(true);
    }

    // ================= HELPER =================

    private void showError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message,
                "Missing Information",
                JOptionPane.ERROR_MESSAGE
        );
    }

    // ================= MAIN =================

    public static void main(String[] args) {
        SwingUtilities.invokeLater(MainDashboard::new);
    }
}
