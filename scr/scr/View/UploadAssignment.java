
package scr.View;

import javax.swing.*;

import scr.Controllers.UploadAssignmentController;

import java.awt.*;
import java.io.File;

public class UploadAssignment extends JFrame {

    JComboBox<AssignmentItem> assignmentBox = new JComboBox<>();

    JTextArea instructionsArea = new JTextArea(4, 30);
    JTextField deadlineField = new JTextField(20);
    JTextField allowedTypesField = new JTextField(20);
    JTextField fileField = new JTextField(25);

    JTextArea commentArea = new JTextArea(3, 30);

    JButton chooseButton = new JButton("Upload");
    JButton submitButton = new JButton("Submit");
    JButton cancelButton = new JButton("Cancel");
    JButton replaceButton = new JButton("Replace File");
    JButton backButton = new JButton("Back");

    JLabel statusLabel = new JLabel("Select an assignment.");

    UploadAssignmentController controller;

    public UploadAssignment(String studentId, String courseId) {

        controller = new UploadAssignmentController(
                this, studentId, courseId
        );

        setTitle("Upload Assignment");
        setSize(750, 650);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        setLayout(new BorderLayout(10, 10));

        JLabel heading = new JLabel("Upload Assignment",
                SwingConstants.CENTER);

        heading.setFont(new Font("Arial", Font.BOLD, 22));
        add(heading, BorderLayout.NORTH);

        JPanel formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();

        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(formPanel, gbc, 0, "Select Assignment:", assignmentBox);

        instructionsArea.setLineWrap(true);
        instructionsArea.setWrapStyleWord(true);
        instructionsArea.setEditable(false);

        addRow(formPanel, gbc, 1, "Instructions:",
                new JScrollPane(instructionsArea));

        deadlineField.setEditable(false);
        allowedTypesField.setEditable(false);
        fileField.setEditable(false);

        addRow(formPanel, gbc, 2, "Deadline:", deadlineField);
        addRow(formPanel, gbc, 3, "Allowed File Types:", allowedTypesField);
        addRow(formPanel, gbc, 4, "Selected File:", fileField);

        addRow(formPanel, gbc, 5, "Comment for Teacher:",
                new JScrollPane(commentArea));

        JPanel buttonPanel = new JPanel(new FlowLayout());

        buttonPanel.add(chooseButton);
        buttonPanel.add(submitButton);
        buttonPanel.add(replaceButton);
        buttonPanel.add(cancelButton);
        buttonPanel.add(backButton);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.add(formPanel, BorderLayout.CENTER);
        centerPanel.add(buttonPanel, BorderLayout.SOUTH);

        add(centerPanel, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        assignmentBox.addActionListener(
                e -> controller.loadAssignmentDetails()
        );

        chooseButton.addActionListener(
                e -> controller.chooseFile()
        );

        submitButton.addActionListener(
                e -> controller.submitAssignment()
        );

        replaceButton.addActionListener(
                e -> controller.replaceFile()
        );

        cancelButton.addActionListener(
                e -> controller.cancelOperation()
        );

        backButton.addActionListener(
                e -> controller.goBack()
        );

        controller.init();

        setVisible(true);
    }

    private void addRow(JPanel panel, GridBagConstraints gbc,
                        int row, String label, Component component) {

        gbc.gridx = 0;
        gbc.gridy = row;
        panel.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        panel.add(component, gbc);
    }

    public JComboBox<AssignmentItem> getAssignmentBox() {
        return assignmentBox;
    }

    public JTextArea getInstructionsArea() {
        return instructionsArea;
    }

    public JTextField getDeadlineField() {
        return deadlineField;
    }

    public JTextField getAllowedTypesField() {
        return allowedTypesField;
    }

    public JTextField getFileField() {
        return fileField;
    }

    public JTextArea getCommentArea() {
        return commentArea;
    }

    public JButton getChooseButton() {
        return chooseButton;
    }

    public JButton getSubmitButton() {
        return submitButton;
    }

    public JButton getReplaceButton() {
        return replaceButton;
    }

    public JLabel getStatusLabel() {
        return statusLabel;
    }

    public void clearFile() {
        fileField.setText("");
    }
}
