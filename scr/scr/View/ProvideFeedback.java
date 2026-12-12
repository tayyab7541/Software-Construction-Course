package scr.View;

import javax.swing.*;

import scr.Controllers.FeedbackController;

import java.awt.*;
import java.io.File;
import java.text.ParseException;
import java.util.Collections;
import java.util.List;

public class ProvideFeedback extends JFrame {

    // ================= FONTS =================

    private final Font labelFont = new Font("Arial", Font.BOLD, 14);
    private final Font headingFont = new Font("Arial", Font.BOLD, 24);

    // ================= UI COMPONENTS =================

    private final JComboBox<Course> courseBox = new JComboBox<>();
    private final JComboBox<Assignment> assignmentBox = new JComboBox<>();

    // Submission list used by Back and Next navigation
    private final DefaultListModel<Submission> submissionModel =
            new DefaultListModel<>();

    private final JList<Submission> submissionList =
            new JList<>(submissionModel);

    private final JTextField studentField = new JTextField();

    private final JTextArea submissionDetails = new JTextArea();
    private final JTextArea commentsArea = new JTextArea();

    private final JSpinner marksSpinner =
            new JSpinner(new SpinnerNumberModel(0, 0, 100, 1));

    private final JButton previousButton;
    private final JButton submitButton;
    private final JButton nextButton;

    private final JLabel counterLabel =
            new JLabel("No student selected", JLabel.CENTER);

    private final JLabel statusLabel = new JLabel(" ");

    private boolean suppressEvents = false;
    private boolean busyState = false;

    // ================= CONTROLLER =================

    private final FeedbackController controller;

    // ================= CONSTRUCTOR =================

    public ProvideFeedback(String teacherId) {

        setTitle("Provide Assignment Feedback");
        setSize(1000, 700);
        setMinimumSize(new Dimension(700, 650));
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        controller = new FeedbackController(this, teacherId);

        // ---------- TITLE ----------

        JLabel heading = new JLabel("Provide Assignment Feedback", JLabel.CENTER);
        heading.setFont(headingFont);
        heading.setBorder(BorderFactory.createEmptyBorder(25, 0, 10, 0));

        add(heading, BorderLayout.NORTH);

        // ---------- FORM ----------

        JPanel form = new JPanel(new GridBagLayout());

        styleComponent(courseBox);
        styleComponent(assignmentBox);

        studentField.setEditable(false);
        studentField.setFont(new Font("Arial", Font.PLAIN, 14));

        submissionDetails.setEditable(false);
        submissionDetails.setLineWrap(true);
        submissionDetails.setWrapStyleWord(true);
        submissionDetails.setFont(new Font("Arial", Font.PLAIN, 14));
        submissionDetails.setText("Select a course and assignment to view submissions.");

        JScrollPane submissionScroll = new JScrollPane(submissionDetails);
        submissionScroll.setPreferredSize(new Dimension(420, 100));

        commentsArea.setLineWrap(true);
        commentsArea.setWrapStyleWord(true);
        commentsArea.setFont(new Font("Arial", Font.PLAIN, 14));

        JScrollPane commentsScroll = new JScrollPane(commentsArea);
        commentsScroll.setPreferredSize(new Dimension(420, 120));

        marksSpinner.setFont(new Font("Arial", Font.PLAIN, 14));

        addRow(form, 0, "Select Course:", courseBox);
        addRow(form, 1, "Select Assignment:", assignmentBox);
        addRow(form, 2, "Student Name:", studentField);
        addRow(form, 3, "Assignment Submission:", submissionScroll);
        addRow(form, 4, "Teacher Comments:", commentsScroll);
        addRow(form, 5, "Assign Grade / Points:", marksSpinner);

        // ---------- STUDENT COUNTER ----------

        counterLabel.setFont(labelFont);

        GridBagConstraints counterGbc = new GridBagConstraints();
        counterGbc.gridx = 0;
        counterGbc.gridy = 6;
        counterGbc.gridwidth = 2;
        counterGbc.insets = new Insets(15, 10, 5, 10);
        counterGbc.anchor = GridBagConstraints.CENTER;

        form.add(counterLabel, counterGbc);

        // ---------- BUTTONS ----------

        previousButton = makeButton("◀ Back");
        submitButton = makeButton("Submit Feedback");
        nextButton = makeButton("Next ▶");

        previousButton.setPreferredSize(new Dimension(120, 40));
        submitButton.setPreferredSize(new Dimension(180, 40));
        nextButton.setPreferredSize(new Dimension(120, 40));

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        buttonPanel.add(previousButton);
        buttonPanel.add(submitButton);
        buttonPanel.add(nextButton);

        GridBagConstraints buttonGbc = new GridBagConstraints();
        buttonGbc.gridx = 0;
        buttonGbc.gridy = 7;
        buttonGbc.gridwidth = 2;
        buttonGbc.insets = new Insets(10, 10, 15, 10);
        buttonGbc.anchor = GridBagConstraints.CENTER;

        form.add(buttonPanel, buttonGbc);

        // ---------- CENTER WRAPPER ----------

        JPanel centerWrapper = new JPanel(new GridBagLayout());
        centerWrapper.add(form);

        add(centerWrapper, BorderLayout.CENTER);

        // ---------- STATUS ----------

        statusLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        add(statusLabel, BorderLayout.SOUTH);

        // ---------- LISTENERS ----------

        attachListeners();

        // ---------- CONTROLLER INITIALIZATION ----------

        controller.init();

        setVisible(true);
    }

    // ================= UI HELPERS =================

    private void styleComponent(JComponent component) {
        component.setFont(new Font("Arial", Font.PLAIN, 14));
    }

    private JButton makeButton(String text) {
        JButton button = new JButton(text);
        button.setFont(labelFont);
        return button;
    }

    private JLabel makeLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(labelFont);
        return label;
    }

    private void addRow(JPanel form, int row, String labelText, JComponent field) {

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.gridy = row;
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        form.add(makeLabel(labelText), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        form.add(field, gbc);
    }

    // ================= EVENT LISTENERS =================

    private void attachListeners() {

        courseBox.addActionListener(e -> {
            if (!suppressEvents) {
                controller.onCourseChanged();
            }
        });

        assignmentBox.addActionListener(e -> {
            if (!suppressEvents) {
                controller.onAssignmentChanged();
            }
        });

        submissionList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !suppressEvents) {
                controller.onSubmissionSelected();
            }
        });

        previousButton.addActionListener(e -> {

            int index = submissionList.getSelectedIndex();

            if (index > 0) {
                submissionList.setSelectedIndex(index - 1);
                submissionList.ensureIndexIsVisible(index - 1);
            }
        });

        submitButton.addActionListener(e -> controller.submitFeedback());

        nextButton.addActionListener(e -> {

            int index = submissionList.getSelectedIndex();

            if (index >= 0 && index < submissionModel.size() - 1) {
                submissionList.setSelectedIndex(index + 1);
                submissionList.ensureIndexIsVisible(index + 1);
            }
        });
    }

    // ================= GETTERS =================

    public Course getSelectedCourse() {
        return courseBox.getSelectedIndex() <= 0
                ? null
                : (Course) courseBox.getSelectedItem();
    }

    public Assignment getSelectedAssignment() {
        return assignmentBox.getSelectedIndex() <= 0
                ? null
                : (Assignment) assignmentBox.getSelectedItem();
    }

    public Submission getSelectedSubmission() {
        return submissionList.getSelectedValue();
    }

    public String getCommentsInput() {
        return commentsArea.getText().trim();
    }

    // Returns -1 when the typed value cannot be read (rejected by validation)
    public int getMarksInput() {

        try {
            marksSpinner.commitEdit();      // accept a value typed but not yet committed
        } catch (ParseException ex) {
            return -1;
        }

        return ((Number) marksSpinner.getValue()).intValue();
    }

    // ================= UI UPDATES =================

    public void setCourses(List<Course> courses) {

        suppressEvents = true;

        courseBox.removeAllItems();
        courseBox.addItem(Course.PLACEHOLDER);

        for (Course c : courses) {
            courseBox.addItem(c);
        }

        courseBox.setSelectedIndex(0);

        suppressEvents = false;
    }

    public void setAssignments(List<Assignment> assignments) {

        suppressEvents = true;

        assignmentBox.removeAllItems();
        assignmentBox.addItem(Assignment.PLACEHOLDER);

        for (Assignment a : assignments) {
            assignmentBox.addItem(a);
        }

        assignmentBox.setSelectedIndex(0);

        suppressEvents = false;
    }

    public void showSubmissions(List<Submission> submissions) {

        submissionModel.clear();

        for (Submission s : submissions) {
            submissionModel.addElement(s);
        }

        submissionList.clearSelection();

        studentField.setText("");

        submissionDetails.setText(
                submissions.isEmpty()
                        ? "No submissions available."
                        : "Select a student's submission."
        );

        counterLabel.setText("No student selected");

        clearFeedbackFields();

        // Automatically select the first submission
        if (!submissionModel.isEmpty()) {
            submissionList.setSelectedIndex(0);
        }

        updateNavigationButtons();
    }

    public void showSubmissionDetails(Submission submission) {

        if (submission == null) {
            return;
        }

        studentField.setText(submission.getStudentName());

        submissionDetails.setText(
                "Student Name: " + submission.getStudentName()
                + "\nStudent ID: " + submission.getStudentId()
                + "\nFile Name: " + submission.getFileName()
                + "\nFile Path: " + submission.getFilePath()
                + "\nSubmission Path: " + submission.getSubmissionPath()
        );

        submissionDetails.setCaretPosition(0);

        int index = submissionList.getSelectedIndex();

        if (index >= 0) {
            counterLabel.setText(
                    "Student " + (index + 1) + " of " + submissionModel.size()
            );
        }

        updateNavigationButtons();
    }

    public void clearFeedbackFields() {
        commentsArea.setText("");
        marksSpinner.setValue(0);
    }

    // Shows previously saved feedback for the selected submission
    public void setFeedback(String comments, int marks) {

        commentsArea.setText(comments == null ? "" : comments);
        commentsArea.setCaretPosition(0);

        marksSpinner.setValue(Math.max(0, Math.min(100, marks)));
    }

    public void resetAssignment() {

        setAssignments(Collections.emptyList());
        showSubmissions(Collections.emptyList());

        studentField.setText("");
        submissionDetails.setText("Select a course and assignment to view submissions.");
        counterLabel.setText("No student selected");

        updateNavigationButtons();
    }

    // ================= CONTROL STATES =================

    public void setControlStates(
            boolean courseSelected,
            boolean assignmentSelected,
            boolean submissionSelected,
            boolean busy) {

        busyState = busy;

        courseBox.setEnabled(!busy);
        assignmentBox.setEnabled(courseSelected && !busy);

        commentsArea.setEnabled(submissionSelected && !busy);
        marksSpinner.setEnabled(submissionSelected && !busy);
        submitButton.setEnabled(submissionSelected && !busy);

        updateNavigationButtons();
    }

    private void updateNavigationButtons() {

        int index = submissionList.getSelectedIndex();

        boolean validSelection =
                courseBox.getSelectedIndex() > 0
                && assignmentBox.getSelectedIndex() > 0;

        previousButton.setEnabled(validSelection && index > 0 && !busyState);

        nextButton.setEnabled(
                validSelection
                && index >= 0
                && index < submissionModel.size() - 1
                && !busyState
        );
    }

    // ================= STATUS =================

    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    // ================= DIALOGS =================

    public void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    public void showError(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }

    // ================= MODEL CLASSES =================

    public static class Course {

        static final Course PLACEHOLDER = new Course("", "-- Select Course --");

        private final String id;
        private final String name;

        public Course(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String getId() {
            return id;
        }

        // Kept for compatibility with older code
        public String getCode() {
            return id;
        }

        public String getName() {
            return name;
        }

        @Override
        public String toString() {
            return id.isEmpty() ? name : id + " - " + name;
        }
    }

    public static class Assignment {

        static final Assignment PLACEHOLDER =
                new Assignment(0, "", "-- Select Assignment --");

        private final int id;
        private final String courseId;
        private final String title;

        public Assignment(int id, String title) {
            this(id, "", title);
        }

        public Assignment(int id, String courseId, String title) {
            this.id = id;
            this.courseId = courseId;
            this.title = title;
        }

        public int getId() {
            return id;
        }

        public String getTitle() {
            return title;
        }

        public String getCourseId() {
            return courseId;
        }

        // Kept for compatibility with older code
        public String getCourseCode() {
            return courseId;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    // One row of student_submit_assignment: identified by (studentId, assignmentId)
    public static class Submission {

        private final int assignmentId;
        private final String studentId;
        private final String studentName;
        private final String filePath;
        private final String submissionPath;

        public Submission(
                int assignmentId,
                String studentId,
                String studentName,
                String filePath,
                String submissionPath) {

            this.assignmentId = assignmentId;
            this.studentId = studentId;
            this.studentName = studentName;
            this.filePath = filePath;
            this.submissionPath = submissionPath;
        }

        public int getAssignmentId() {
            return assignmentId;
        }

        public String getStudentId() {
            return studentId;
        }

        public String getStudentName() {
            return studentName;
        }

        public String getFilePath() {
            return filePath == null ? "" : filePath;
        }

        public String getSubmissionPath() {
            return submissionPath == null ? "" : submissionPath;
        }

        // Derived from the stored path (the table has no file_name column)
        public String getFileName() {

            String path = !getFilePath().isEmpty() ? getFilePath() : getSubmissionPath();

            return path.isEmpty() ? "N/A" : new File(path).getName();
        }

        @Override
        public String toString() {
            return studentName + " (" + studentId + ")";
        }
    }

    // ================= MAIN =================

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ProvideFeedback("T-001"));
    }
}