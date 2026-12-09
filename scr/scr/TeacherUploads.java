package scr;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.text.ParseException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;


public class TeacherUploads extends JFrame {

    private static final String CATEGORY_PLACEHOLDER = "-- Select Category --";
    private static final String[] CATEGORY_ITEMS = buildCategoryItems();   // built once, reused

    // ---------- UI components (private: the controller uses the getters below) ----------
    private final JComboBox<Course> courseBox = new JComboBox<>();
    private final JComboBox<String> categoryBox = new JComboBox<>(CATEGORY_ITEMS);

    private final DefaultListModel<MaterialItem> materialModel = new DefaultListModel<>();
    private final JList<MaterialItem> materialList = new JList<>(materialModel);

    private final DefaultListModel<File> previewModel = new DefaultListModel<>();
    private final JList<File> previewList = new JList<>(previewModel);

    // Assignment-only fields (alternative flow 3A)
    private final JSpinner deadlineSpinner =
        new JSpinner(new SpinnerDateModel(defaultDeadline(), null, null, Calendar.DAY_OF_MONTH));
    private final JTextArea instructionsArea = new JTextArea(3, 20);
    private final JPanel assignmentPanel = new JPanel(new GridBagLayout());

    private final JButton openButton;
    private final JButton chooseButton;
    private final JButton cloudButton;
    private final JButton removeButton;
    private final JButton confirmButton;
    private final JButton cancelButton;

    private final JLabel statusLabel = new JLabel(" ");

    private JFileChooser fileChooser;            // created on first use, then reused (remembers the last folder)
    private boolean suppressEvents = false;      // true while the view changes dropdowns by itself

    private final CourseMaterialController controller;

    /** Opens the screen with ALL courses (useful for testing). */
    public TeacherUploads() {
        this(null);
    }

    /**
     * @param teacherId id of the signed-in teacher; only the courses whose teacher_id matches
     *                  are listed. Pass null or "" to list every course.
     */
    public TeacherUploads(String teacherId) {
        setTitle("Upload Course Material");
        setSize(1000, 750);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        controller = new CourseMaterialController(this, teacherId);

        // Heading
        JLabel heading = new JLabel("Upload Course Material", JLabel.CENTER);
        heading.setFont(new Font("Arial", Font.BOLD, 24));
        add(heading, BorderLayout.NORTH);

        // Buttons (each one simply calls a controller method)
        openButton    = makeButton("Open Selected File", controller::openSelectedMaterial);
        chooseButton  = makeButton("Choose Files...", controller::chooseFilesFromComputer);
        cloudButton   = makeButton("From Cloud Storage...", controller::chooseFilesFromCloud);
        removeButton  = makeButton("Remove Selected", controller::removeSelectedFromPreview);
        confirmButton = makeButton("Confirm Upload", controller::confirmUpload);
        cancelButton  = makeButton("Cancel", controller::cancelUpload);

        // Main form
        JPanel mainPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 10, 8, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(mainPanel, gbc, 0, "Course:", courseBox);
        addRow(mainPanel, gbc, 1, "Category:", categoryBox);

        buildAssignmentPanel();
        addFullWidth(mainPanel, gbc, 2, assignmentPanel, 0, GridBagConstraints.HORIZONTAL);

        // Previously uploaded material (steps 2 and 4)
        addFullWidth(mainPanel, gbc, 3, boldLabel("Previously Uploaded Material:"), 0, GridBagConstraints.HORIZONTAL);
        materialList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        addFullWidth(mainPanel, gbc, 4, new JScrollPane(materialList), 1, GridBagConstraints.BOTH);
        addFullWidth(mainPanel, gbc, 5, flowPanel(openButton), 0, GridBagConstraints.HORIZONTAL);

        // Files chosen for upload (step 8 preview)
        addFullWidth(mainPanel, gbc, 6, boldLabel("Files to Upload (Preview):"), 0, GridBagConstraints.HORIZONTAL);
        previewList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        previewList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                File f = (File) value;
                setText(f.getName() + "   (" + formatSize(f.length()) + ")");
                return this;
            }
        });
        addFullWidth(mainPanel, gbc, 7, new JScrollPane(previewList), 1, GridBagConstraints.BOTH);
        addFullWidth(mainPanel, gbc, 8,
            flowPanel(chooseButton, cloudButton, removeButton, confirmButton, cancelButton),
            0, GridBagConstraints.HORIZONTAL);

        add(mainPanel, BorderLayout.CENTER);

        // Status bar
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        add(statusLabel, BorderLayout.SOUTH);

        installInputFilters();
        attachInputListeners();

        // Load the data only after the UI is completely built
        controller.init();

        setVisible(true);
    }

    // ===================== UI BUILDING =====================

    /** The deadline/instructions block shown only for the "Assignments" category (alternative flow 3A). */
    private void buildAssignmentPanel() {
        deadlineSpinner.setEditor(new JSpinner.DateEditor(deadlineSpinner, "dd/MM/yyyy HH:mm"));
        instructionsArea.setLineWrap(true);
        instructionsArea.setWrapStyleWord(true);

        assignmentPanel.setBorder(BorderFactory.createTitledBorder("Assignment Details"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        c.gridx = 0; c.gridy = 0; c.weightx = 0;
        assignmentPanel.add(new JLabel("Deadline (dd/MM/yyyy HH:mm):"), c);
        c.gridx = 1; c.weightx = 1;
        assignmentPanel.add(deadlineSpinner, c);

        c.gridx = 0; c.gridy = 1; c.weightx = 0;
        assignmentPanel.add(new JLabel("Instructions:"), c);
        c.gridx = 1; c.weightx = 1;
        assignmentPanel.add(new JScrollPane(instructionsArea), c);

        assignmentPanel.setVisible(false);   // shown only when "Assignments" is selected
    }

    private static Date defaultDeadline() {
        return new Date(System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000);   // one week from now
    }

    private static String[] buildCategoryItems() {
        Category[] all = Category.values();
        String[] items = new String[all.length + 1];
        items[0] = CATEGORY_PLACEHOLDER;
        for (int i = 0; i < all.length; i++) {
            items[i + 1] = all[i].getLabel();
        }
        return items;
    }

    // ===================== INPUT RESTRICTIONS =====================

    /** Stops the instructions text from growing past the allowed length. */
    private void installInputFilters() {
        ((AbstractDocument) instructionsArea.getDocument()).setDocumentFilter(
            new LengthFilter(CourseMaterialController.MAX_INSTRUCTIONS_LENGTH));
    }

    /** Accepts an edit only if the resulting text still fits the maximum length. */
    private static class LengthFilter extends DocumentFilter {
        private final int maxLength;

        LengthFilter(int maxLength) {
            this.maxLength = maxLength;
        }

        @Override
        public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr)
                throws BadLocationException {
            replace(fb, offset, 0, text, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attr)
                throws BadLocationException {
            if (text == null) {                       // pure deletion
                super.replace(fb, offset, length, text, attr);
                return;
            }
            if (fb.getDocument().getLength() - length + text.length() <= maxLength) {
                super.replace(fb, offset, length, text, attr);
            }
            // otherwise the edit is silently ignored
        }
    }

    // ===================== INPUT CAPTURE LISTENERS =====================

    /** Connects every input component to the controller so each change is captured. */
    private void attachInputListeners() {

        courseBox.addActionListener(e -> {
            if (!suppressEvents) controller.onCourseChanged();
        });
        categoryBox.addActionListener(e -> {
            if (!suppressEvents) controller.onCategoryChanged();
        });

        deadlineSpinner.addChangeListener(e -> controller.captureInput());

        instructionsArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { controller.captureInput(); }
            @Override public void removeUpdate(DocumentEvent e)  { controller.captureInput(); }
            @Override public void changedUpdate(DocumentEvent e) { controller.captureInput(); }
        });

        // Double-clicking a previously uploaded file opens it (alternative flow 5A)
        materialList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) controller.openSelectedMaterial();
            }
        });
    }

    // ===================== LAYOUT HELPERS (reused for every row) =====================

    /** Adds "label | component" on one row. */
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

    /** Adds one component spanning both columns. */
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

    private JLabel boldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Arial", Font.BOLD, 16));
        return label;
    }

    private JPanel flowPanel(JComponent... components) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent c : components) {
            panel.add(c);
        }
        return panel;
    }

    // ===================== METHODS USED BY THE CONTROLLER =====================

    // --- Read user input ---

    /** Selected course, or null if the placeholder is still selected. */
    public Course getSelectedCourse() {
        int index = courseBox.getSelectedIndex();
        return index <= 0 ? null : courseBox.getItemAt(index);
    }

    /** Selected category, or null if the placeholder is still selected. */
    public Category getSelectedCategory() {
        int index = categoryBox.getSelectedIndex();
        return index <= 0 ? null : Category.values()[index - 1];
    }

    /** Deadline typed or chosen by the teacher (commits half-typed text first). */
    public Date getDeadlineInput() {
        try {
            deadlineSpinner.commitEdit();
        } catch (ParseException ignored) {
            // invalid text: the spinner keeps its last valid value
        }
        return ((SpinnerDateModel) deadlineSpinner.getModel()).getDate();
    }

    public String getInstructionsInput()          { return instructionsArea.getText().trim(); }
    public MaterialItem getSelectedMaterial()     { return materialList.getSelectedValue(); }
    public List<File> getSelectedPreviewFiles()   { return previewList.getSelectedValuesList(); }

    public File[] askFilesFromComputer() {
        if (fileChooser == null) {
            fileChooser = new JFileChooser();
            fileChooser.setDialogTitle("Select course material files");
            fileChooser.setMultiSelectionEnabled(true);
            fileChooser.setAcceptAllFileFilterUsed(false);
            fileChooser.setFileFilter(new FileNameExtensionFilter(
                "Allowed files (" + String.join(", ", CourseMaterialController.ALLOWED_EXTENSIONS) + ")",
                CourseMaterialController.ALLOWED_EXTENSIONS));
        }
        return fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION
            ? fileChooser.getSelectedFiles()
            : new File[0];
    }

    // --- Update the UI ---

    public void setCourses(List<Course> courses) {
        suppressEvents = true;
        try {
            DefaultComboBoxModel<Course> model = new DefaultComboBoxModel<>();
            model.addElement(Course.PLACEHOLDER);
            for (Course c : courses) {
                model.addElement(c);
            }
            courseBox.setModel(model);
            courseBox.setSelectedIndex(0);
        } finally {
            suppressEvents = false;
        }
    }

    public void resetCategory() {
        suppressEvents = true;
        try {
            categoryBox.setSelectedIndex(0);
        } finally {
            suppressEvents = false;
        }
    }

    /** Replaces the "previously uploaded material" list. */
    public void showMaterial(List<MaterialItem> items) {
        materialModel.clear();
        for (MaterialItem item : items) {
            materialModel.addElement(item);
        }
    }

    /** Replaces the preview list (step 8). */
    public void showPreview(List<File> files) {
        previewModel.clear();
        for (File f : files) {
            previewModel.addElement(f);
        }
    }

    public void setAssignmentPanelVisible(boolean visible) {
        assignmentPanel.setVisible(visible);
        revalidate();
        repaint();
    }

    public void resetAssignmentFields() {
        deadlineSpinner.setValue(defaultDeadline());
        instructionsArea.setText("");
    }

  
    public void setControlStates(boolean courseSelected, boolean categorySelected,
                                 boolean hasFiles, boolean busy) {
        boolean canChoose = courseSelected && categorySelected && !busy;

        courseBox.setEnabled(!busy);
        categoryBox.setEnabled(courseSelected && !busy);
        deadlineSpinner.setEnabled(!busy);
        instructionsArea.setEnabled(!busy);

        openButton.setEnabled(!busy);
        chooseButton.setEnabled(canChoose);
        cloudButton.setEnabled(canChoose);
        removeButton.setEnabled(hasFiles && !busy);
        confirmButton.setEnabled(hasFiles && canChoose);
        cancelButton.setEnabled(hasFiles && !busy);
    }

    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    // --- Dialogs ---
    public void showMessage(String msg) {
        JOptionPane.showMessageDialog(this, msg);
    }

    public void showError(String title, String msg) {
        JOptionPane.showMessageDialog(this, msg, title, JOptionPane.ERROR_MESSAGE);
    }

    // ===================== HELPERS =====================

    /** Converts a size in bytes to text such as "850 B", "12.5 KB" or "3.2 MB". */
    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        return String.format(Locale.ROOT, "%.1f MB", kb / 1024.0);
    }

    // ===================== MODEL CLASSES =====================

    public enum Category {
        ASSIGNMENTS("Assignments"),
        LECTURES("Lectures"),
        RESOURCES("Resources"),
        GRADES("Grades / Marks Sheet");

        private final String label;

        Category(String label) { this.label = label; }

        public String getLabel() { return label; }

        @Override public String toString() { return label; }
    }

    public static class Course {
        static final Course PLACEHOLDER = new Course("", "-- Select Course --");
        private final String code;
        private final String name;

        public Course(String code, String name) {
            this.code = code;
            this.name = name;
        }

        public String getCode() { return code; }
        public String getName() { return name; }

        @Override public String toString() {
            return code.isEmpty() ? name : code + " - " + name;
        }
    }

    /** One uploaded file. Maps to a row of course_material. */
    public static class MaterialItem {
        private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

        private final String courseCode;        // course_id
        private final Category category;        // course_material_catagory
        private final String fileName;          // taken from material_path
        private final String storedPath;        // material_path
        private final long sizeBytes;           // read from disk; -1 if the file was not found
        private final LocalDateTime uploadedAt; // upload_date
        private final LocalDateTime deadline;   // only for assignments, otherwise null
        private final String instructions;      // only for assignments, otherwise null

        public MaterialItem(String courseCode, Category category, String fileName, String storedPath,
                            long sizeBytes, LocalDateTime uploadedAt,
                            LocalDateTime deadline, String instructions) {
            this.courseCode = courseCode;
            this.category = category;
            this.fileName = fileName;
            this.storedPath = storedPath;
            this.sizeBytes = sizeBytes;
            this.uploadedAt = uploadedAt;
            this.deadline = deadline;
            this.instructions = instructions;
        }

        public String getCourseCode()        { return courseCode; }
        public Category getCategory()        { return category; }
        public String getFileName()          { return fileName; }
        public String getStoredPath()        { return storedPath; }
        public long getSizeBytes()           { return sizeBytes; }
        public LocalDateTime getUploadedAt() { return uploadedAt; }
        public LocalDateTime getDeadline()   { return deadline; }
        public String getInstructions()      { return instructions; }

        @Override
        public String toString() {
            String text = fileName
                + "  |  " + (sizeBytes < 0 ? "file not found" : formatSize(sizeBytes))
                + "  |  Uploaded " + (uploadedAt == null ? "N/A" : uploadedAt.format(DATE_FORMAT));
            if (deadline != null) {
                text += "  |  Due " + deadline.format(DATE_FORMAT);
            }
            return text;
        }
    }

    // ===================== MAIN =====================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(TeacherUploads::new);
    }
}