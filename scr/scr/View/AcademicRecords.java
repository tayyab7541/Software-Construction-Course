package scr.View;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import scr.Controllers.AcademicRecordsController;

import java.awt.*;
import java.awt.print.PrinterException;
import java.text.MessageFormat;

public class AcademicRecords extends JFrame {

    private final Font labelFont = new Font("Arial", Font.BOLD, 14);

    private JComboBox<String> studentBox;   // editable: pick or type a student ID
    private JComboBox<String> recordBox;    // filter: "All Records" or one record ID
    private JTextField cgpaField;

    private JButton fetchButton;
    private JButton backButton;
    private JButton printButton;

    private JTable recordsTable;
    private DefaultTableModel recordsModel;

    private JLabel statusLabel;

    private AcademicRecordsController controller;

    // Opens the screen showing records for all students
    public AcademicRecords() {
        this(null);
    }

    // Opens the screen showing records for the given student
    public AcademicRecords(String studentId) {

        controller = new AcademicRecordsController(this, studentId);

        setTitle("View Academic Records");
        setSize(1000, 700);
        setMinimumSize(new Dimension(800, 650));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());

        // ================= HEADER =================

        JLabel heading = new JLabel("View Academic Records", SwingConstants.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 24));
        heading.setBorder(BorderFactory.createEmptyBorder(25, 0, 10, 0));
        add(heading, BorderLayout.NORTH);

        // ================= SEARCH FORM =================

        studentBox = new JComboBox<>();
        studentBox.setEditable(true);                       // user can type an ID
        studentBox.setPreferredSize(new Dimension(220, 30));
        studentBox.setMaximumRowCount(10);
        studentBox.setToolTipText("Select or type a Student ID. Leave blank to show all students.");

        recordBox = new JComboBox<>();
        recordBox.setPreferredSize(new Dimension(220, 30));
        recordBox.setMaximumRowCount(9);

        cgpaField = new JTextField("N/A", 20);
        cgpaField.setEditable(false);
        cgpaField.setFont(labelFont);

        fetchButton = new JButton("Fetch Records");
        fetchButton.setPreferredSize(new Dimension(200, 40));

        JPanel form = new JPanel(new GridBagLayout());

        addFormRow(form, 0, "Student ID:", studentBox);
        addFormRow(form, 1, "Record ID:", recordBox);
        addFormRow(form, 2, "Overall CGPA:", cgpaField);

        GridBagConstraints buttonConstraints = new GridBagConstraints();
        buttonConstraints.gridx = 0;
        buttonConstraints.gridy = 3;
        buttonConstraints.gridwidth = 2;
        buttonConstraints.insets = new Insets(15, 10, 10, 10);
        buttonConstraints.anchor = GridBagConstraints.CENTER;
        form.add(fetchButton, buttonConstraints);

        JPanel formWrapper = new JPanel(new GridBagLayout());
        formWrapper.add(form);

        // ================= TABLE (always visible) =================

        String[] columns = {"Student ID", "Record ID", "GPA", "Status"};

        recordsModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        recordsTable = new JTable(recordsModel);
        recordsTable.setRowHeight(30);
        recordsTable.setFont(new Font("Arial", Font.PLAIN, 13));
        recordsTable.getTableHeader().setFont(new Font("Arial", Font.BOLD, 13));
        recordsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        recordsTable.setAutoCreateRowSorter(true);          // click headers to sort

        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(SwingConstants.CENTER);

        for (int i = 0; i < recordsTable.getColumnCount(); i++) {
            recordsTable.getColumnModel().getColumn(i).setCellRenderer(center);
        }

        JLabel recordsHeading = new JLabel("Academic Records", SwingConstants.CENTER);
        recordsHeading.setFont(new Font("Arial", Font.BOLD, 18));

        JPanel recordsPanel = new JPanel(new BorderLayout(10, 10));
        recordsPanel.add(recordsHeading, BorderLayout.NORTH);
        recordsPanel.add(new JScrollPane(recordsTable), BorderLayout.CENTER);

        // ================= STATUS =================

        statusLabel = new JLabel(" ", SwingConstants.CENTER);
        statusLabel.setFont(labelFont);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        // ================= MAIN PANEL =================

        JPanel mainPanel = new JPanel(new BorderLayout(15, 15));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 40, 10, 40));

        mainPanel.add(formWrapper, BorderLayout.NORTH);
        mainPanel.add(recordsPanel, BorderLayout.CENTER);
        mainPanel.add(statusLabel, BorderLayout.SOUTH);

        add(mainPanel, BorderLayout.CENTER);

        // ================= BOTTOM BUTTON BAR =================

        backButton = new JButton("◀ Back to Dashboard");
        printButton = new JButton("Print / Save as PDF");

        backButton.setPreferredSize(new Dimension(180, 36));
        printButton.setPreferredSize(new Dimension(180, 36));

        JPanel bottomBar = new JPanel(new BorderLayout());
        bottomBar.setBorder(BorderFactory.createEmptyBorder(10, 40, 20, 40));
        bottomBar.add(backButton, BorderLayout.WEST);

        JPanel printWrapper = new JPanel(new FlowLayout(FlowLayout.CENTER));
        printWrapper.add(printButton);
        bottomBar.add(printWrapper, BorderLayout.CENTER);

        add(bottomBar, BorderLayout.SOUTH);

        // ================= EVENTS =================

        // Fires when a student is picked from the list OR Enter is pressed after typing
        studentBox.addActionListener(e -> controller.fetchRecords());

        // Filters the already-loaded rows by Record ID
        recordBox.addActionListener(e -> controller.applyRecordFilter());

        fetchButton.addActionListener(e -> controller.fetchRecords());
        backButton.addActionListener(e -> controller.goBack());
        printButton.addActionListener(e -> printRecords());

        // ================= INITIALIZATION =================

        setVisible(true);
        controller.init();      // loads student list + shows records by default
    }

    // ================= FORM ROW HELPER =================

    private void addFormRow(JPanel form, int row, String labelText, JComponent field) {

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 10, 8, 10);
        gbc.gridy = row;
        gbc.anchor = GridBagConstraints.WEST;

        JLabel label = new JLabel(labelText);
        label.setFont(labelFont);

        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        form.add(label, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        form.add(field, gbc);
    }

    // ================= PRINT RECORDS =================

    private void printRecords() {

        if (recordsModel.getRowCount() == 0) {
            JOptionPane.showMessageDialog(
                    this,
                    "There are no academic records to print.",
                    "No Records",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        try {

            String student = getSelectedStudentId();

            String header = "Academic Records - "
                    + (student.isEmpty() ? "All Students" : "Student " + student)
                    + " (CGPA: " + cgpaField.getText() + ")";

            // MessageFormat treats ' { } specially, so escape them
            header = header.replace("'", "''")
                           .replace("{", "'{'")
                           .replace("}", "'}'");

            recordsTable.print(
                    JTable.PrintMode.FIT_WIDTH,
                    new MessageFormat(header),
                    new MessageFormat("Page {0}")
            );

        } catch (PrinterException ex) {

            JOptionPane.showMessageDialog(
                    this,
                    "Printing failed: " + ex.getMessage(),
                    "Print Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    // ================= HELPERS =================

    // Text currently in the Student ID box (typed or selected), trimmed
    public String getSelectedStudentId() {

        Object item = studentBox.getEditor().getItem();

        return item == null ? "" : item.toString().trim();
    }

    // ================= GETTERS =================

    public JComboBox<String> getStudentBox() {
        return studentBox;
    }

    public JComboBox<String> getRecordBox() {
        return recordBox;
    }

    // Kept so older code that called getSemesterBox() still compiles
    public JComboBox<String> getSemesterBox() {
        return recordBox;
    }

    public JButton getFetchButton() {
        return fetchButton;
    }

    // Kept so older code that called getViewButton() still compiles
    public JButton getViewButton() {
        return fetchButton;
    }

    public JButton getBackButton() {
        return backButton;
    }

    public DefaultTableModel getRecordsModel() {
        return recordsModel;
    }

    public JLabel getStatusLabel() {
        return statusLabel;
    }

    public JTextField getCgpaField() {
        return cgpaField;
    }
}