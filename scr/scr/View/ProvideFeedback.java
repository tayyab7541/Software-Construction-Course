package scr.View;

import scr.Controllers.FeedbackController;
import scr.Controllers.UserSession;
import scr.Model_classes.FeedbackModel;
import scr.Model_classes.FeedbackModel.Assignment;
import scr.Model_classes.FeedbackModel.Course;
import scr.Model_classes.FeedbackModel.Submission;

import javax.swing.*;
import java.awt.*;
import java.text.ParseException;
import java.util.List;

/** VIEW: Swing UI only. Displays data and forwards user actions to the controller. */
public class ProvideFeedback extends JFrame {

    // ================= FONTS =================

    private final Font labelFont = new Font("Arial", Font.BOLD, 14);
    private final Font headingFont = new Font("Arial", Font.BOLD, 24);

    // ================= PLACEHOLDERS (UI only) =================

    private final Course coursePlaceholder = new Course("", "-- Select Course --");
    private final Assignment assignmentPlaceholder = new Assignment(0, "", "-- Select Assignment --");

    // ================= UI COMPONENTS =================

    private final JComboBox<Course> courseBox = new JComboBox<>();
    private final JComboBox<Assignment> assignmentBox = new JComboBox<>();

    private final DefaultListModel<Submission> submissionModel = new DefaultListModel<>();
    private final JList<Submission> submissionList = new JList<>(submissionModel);

    private final JTextField studentField = new JTextField();
    private final JTextArea submissionDetails = new JTextArea();
    private final JTextArea commentsArea = new JTextArea();

    private final JSpinner marksSpinner =
            new JSpinner(new SpinnerNumberModel(0, FeedbackModel.MIN_MARKS, FeedbackModel.MAX_MARKS, 1));

    private final JButton previousButton;
    private final JButton submitButton;
    private final JButton nextButton;

    private final JLabel counterLabel = new JLabel("No student selected", JLabel.CENTER);
    private final JLabel statusLabel = new JLabel(" ");

    private boolean suppressEvents = false;
    private boolean busyState = false;

    // ================= CONTROLLER =================

    private final FeedbackController controller;

    // ================= CONSTRUCTOR =================

    public ProvideFeedback(UserSession session) {
        if (session == null) {
            throw new IllegalArgumentException("An authenticated session is required.");
        }

        setTitle("Provide Assignment Feedback");
        setSize(1000, 700);
        setMinimumSize(new Dimension(700, 650));
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        controller = new FeedbackController(this, new FeedbackModel(), session);

        JLabel heading = new JLabel("Provide Assignment Feedback", JLabel.CENTER);
        heading.setFont(headingFont);
        heading.setBorder(BorderFactory.createEmptyBorder(25, 0, 10, 0));
        add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());

        styleComponent(courseBox);
        styleComponent(assignmentBox);

        courseBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value == coursePlaceholder) setText(coursePlaceholder.getTitle());
                return this;
            }
        });

        assignmentBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value == assignmentPlaceholder) setText(assignmentPlaceholder.getTitle());
                return this;
            }
        });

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

        counterLabel.setFont(labelFont);

        GridBagConstraints counterGbc = new GridBagConstraints();
        counterGbc.gridx = 0;
        counterGbc.gridy = 6;
        counterGbc.gridwidth = 2;
        counterGbc.insets = new Insets(15, 10, 5, 10);
        counterGbc.anchor = GridBagConstraints.CENTER;
        form.add(counterLabel, counterGbc);

        previousButton = makeButton("Previous Student");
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

        JPanel centerWrapper = new JPanel(new GridBagLayout());
        centerWrapper.add(form);
        add(centerWrapper, BorderLayout.CENTER);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        add(statusLabel, BorderLayout.SOUTH);

        attachListeners();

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
            if (!suppressEvents) controller.onCourseChanged();
        });

        assignmentBox.addActionListener(e -> {
            if (!suppressEvents) controller.onAssignmentChanged();
        });

        submissionList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !suppressEvents) controller.onSubmissionSelected();
        });

        // Back / Next only move the list selection (pure UI navigation)
        previousButton.addActionListener(e -> {
            int index = submissionList.getSelectedIndex();
            if (index > 0) {
                submissionList.setSelectedIndex(index - 1);
                submissionList.ensureIndexIsVisible(index - 1);
            }
        });

        nextButton.addActionListener(e -> {
            int index = submissionList.getSelectedIndex();
            if (index >= 0 && index < submissionModel.size() - 1) {
                submissionList.setSelectedIndex(index + 1);
                submissionList.ensureIndexIsVisible(index + 1);
            }
        });

        submitButton.addActionListener(e -> controller.submitFeedback());
    }

    // ================= INPUT (read by controller) =================

    public Course getSelectedCourse() {
        return courseBox.getSelectedIndex() <= 0 ? null : (Course) courseBox.getSelectedItem();
    }

    public Assignment getSelectedAssignment() {
        return assignmentBox.getSelectedIndex() <= 0 ? null : (Assignment) assignmentBox.getSelectedItem();
    }

    public Submission getSelectedSubmission() {
        return submissionList.getSelectedValue();
    }

    public String getCommentsInput() {
        return commentsArea.getText().trim();
    }

    // Returns -1 when the typed value cannot be read (rejected by the model's validation)
    public int getMarksInput() {
        try {
            marksSpinner.commitEdit();
        } catch (ParseException ex) {
            return -1;
        }
        return ((Number) marksSpinner.getValue()).intValue();
    }

    // ================= OUTPUT (called by controller) =================

    public void setCourses(List<Course> courses) {
        suppressEvents = true;
        courseBox.removeAllItems();
        courseBox.addItem(coursePlaceholder);
        for (Course c : courses) courseBox.addItem(c);
        courseBox.setSelectedIndex(0);
        suppressEvents = false;
    }

    public void setAssignments(List<Assignment> assignments) {
        suppressEvents = true;
        assignmentBox.removeAllItems();
        assignmentBox.addItem(assignmentPlaceholder);
        for (Assignment a : assignments) assignmentBox.addItem(a);
        assignmentBox.setSelectedIndex(0);
        suppressEvents = false;
    }

    public void showSubmissions(List<Submission> submissions) {

        suppressEvents = true;
        submissionModel.clear();
        for (Submission s : submissions) submissionModel.addElement(s);
        submissionList.clearSelection();
        suppressEvents = false;

        studentField.setText("");
        submissionDetails.setText(submissions.isEmpty()
                ? "No submissions available."
                : "Select a student's submission.");
        counterLabel.setText("No student selected");
        clearFeedbackFields();

        // Automatically select the first submission (fires the listener -> controller)
        if (!submissionModel.isEmpty()) {
            submissionList.setSelectedIndex(0);
        }

        updateNavigationButtons();
    }

    public void showSubmissionDetails(Submission submission) {

        if (submission == null) return;

        studentField.setText(submission.getStudentName());

        submissionDetails.setText(
                "Student Name: " + submission.getStudentName()
                + "\nStudent ID: " + submission.getStudentId()
                + "\nFile Name: " + submission.getFileName()
                + "\nFile Path: " + submission.getFilePath()
                + "\nSubmission Date: " + submission.getSubmissionDate()
        );
        submissionDetails.setCaretPosition(0);

        int index = submissionList.getSelectedIndex();
        if (index >= 0) {
            counterLabel.setText("Student " + (index + 1) + " of " + submissionModel.size());
        }

        updateNavigationButtons();
    }

    public void clearFeedbackFields() {
        commentsArea.setText("");
        marksSpinner.setValue(0);
    }

    public void setFeedback(String comments, int marks) {
        commentsArea.setText(comments == null ? "" : comments);
        commentsArea.setCaretPosition(0);
        marksSpinner.setValue(Math.max(FeedbackModel.MIN_MARKS, Math.min(FeedbackModel.MAX_MARKS, marks)));
    }

    public void resetAssignment() {
        setAssignments(java.util.Collections.<Assignment>emptyList());
        showSubmissions(java.util.Collections.<Submission>emptyList());
        studentField.setText("");
        submissionDetails.setText("Select a course and assignment to view submissions.");
        counterLabel.setText("No student selected");
        updateNavigationButtons();
    }

    // ================= CONTROL STATES =================

    public void setControlStates(boolean courseSelected, boolean assignmentSelected,
                                 boolean submissionSelected, boolean busy) {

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

        boolean validSelection = courseBox.getSelectedIndex() > 0
                && assignmentBox.getSelectedIndex() > 0;

        previousButton.setEnabled(validSelection && index > 0 && !busyState);

        nextButton.setEnabled(validSelection
                && index >= 0
                && index < submissionModel.size() - 1
                && !busyState);
    }

    // ================= STATUS & DIALOGS =================

    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    public void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    public void showError(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }

    public boolean confirmEmptyFeedback() {
        return JOptionPane.showConfirmDialog(this,
                "You have not entered comments or marks.\nDo you want to submit empty feedback?",
                "Confirm Feedback",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    // ================= MAIN =================

}