package scr.View;

import scr.Controllers.LoginController;
import scr.Model_classes.User_Login.AssignmentDeadline;
import scr.Model_classes.User_Login.Role;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * VIEW layer: one window with three pages.
 *   Page 1 (roles)     : Login as Student / Faculty / Admin
 *   Page 2 (form)      : ID + password of the chosen role
 *   Page 3 (dashboard) : only the screens that the logged-in role may open
 *        Faculty : Provide Feedback, Upload Course Material
 *        Student : View Academic Records, Submit Assignment (+ upcoming assignments and deadlines)
 *        Admin   : Manage Students, Manage Courses
 */
public class LoginScreen extends JFrame {

    private static final String PAGE_ROLES     = "roles";
    private static final String PAGE_FORM      = "form";
    private static final String PAGE_DASHBOARD = "dashboard";

    private final CardLayout pages = new CardLayout();
    private final JPanel pagePanel = new JPanel(pages);
    private final JLabel heading = new JLabel("Welcome", JLabel.CENTER);

    // login form
    private final JLabel formTitle = new JLabel("", JLabel.CENTER);
    private final JLabel idLabel = new JLabel("ID:");
    private final JTextField idField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);
    private final JButton loginButton = new JButton("Login");
    private final JButton backButton = new JButton("Back");

    // dashboard
    private final JLabel welcomeLabel = new JLabel("", JLabel.CENTER);
    private final JPanel modulesPanel = new JPanel(new GridLayout(0, 2, 15, 15));
    private final JPanel deadlinePanel = new JPanel(new BorderLayout(5, 5));
    private final DefaultListModel<AssignmentDeadline> deadlineModel = new DefaultListModel<>();
    private final JList<AssignmentDeadline> deadlineList = new JList<>(deadlineModel);
    private final JLabel deadlineStatus = new JLabel(" ");

    private final JLabel statusLabel = new JLabel(" ", JLabel.CENTER);

    private final LoginController controller;

    public LoginScreen() {
        setTitle("Academic Management System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        controller = new LoginController(this);

        heading.setFont(new Font("Arial", Font.BOLD, 26));
        heading.setBorder(BorderFactory.createEmptyBorder(15, 0, 0, 0));
        add(heading, BorderLayout.NORTH);

        pagePanel.add(buildRolePage(), PAGE_ROLES);
        pagePanel.add(buildFormPage(), PAGE_FORM);
        pagePanel.add(buildDashboardPage(), PAGE_DASHBOARD);
        add(pagePanel, BorderLayout.CENTER);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(backButton, BorderLayout.WEST);
        footer.add(statusLabel, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        loginButton.addActionListener(e -> controller.login());
        backButton.addActionListener(e -> controller.back());
        getRootPane().setDefaultButton(loginButton);   // Enter key presses "Login"

        showRoleButtons();
        setVisible(true);
    }

    // ===================== UI BUILDING =====================

    /** Page 1: three big buttons. */
    private JPanel buildRolePage() {
        JPanel panel = new JPanel(new GridLayout(3, 1, 0, 15));
        panel.setBorder(BorderFactory.createEmptyBorder(30, 90, 30, 90));

        panel.add(makeRoleButton("Login as Student", Role.STUDENT));
        panel.add(makeRoleButton("Login as Faculty", Role.TEACHER));
        panel.add(makeRoleButton("Login as Admin", Role.ADMIN));
        return panel;
    }

    private JButton makeRoleButton(String text, Role role) {
        JButton button = new JButton(text);
        button.setFont(new Font("Arial", Font.BOLD, 16));
        button.addActionListener(e -> controller.selectRole(role));
        return button;
    }

    /** Page 2: ID + password + Login/Back. */
    private JPanel buildFormPage() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(8, 10, 8, 10);
        c.fill = GridBagConstraints.HORIZONTAL;

        formTitle.setFont(new Font("Arial", Font.BOLD, 20));
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2; c.weightx = 1;
        panel.add(formTitle, c);

        c.gridwidth = 1; c.gridy = 1; c.gridx = 0; c.weightx = 0;
        panel.add(idLabel, c);
        c.gridx = 1; c.weightx = 1;
        panel.add(idField, c);

        c.gridy = 2; c.gridx = 0; c.weightx = 0;
        panel.add(new JLabel("Password:"), c);
        c.gridx = 1; c.weightx = 1;
        panel.add(passwordField, c);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        buttons.add(loginButton);
        c.gridy = 3; c.gridx = 0; c.gridwidth = 2;
        panel.add(buttons, c);

        return panel;
    }

    /** Page 3: welcome line, role buttons (filled in by showDashboard) and the student's deadline list. */
    private JPanel buildDashboardPage() {
        JPanel page = new JPanel(new BorderLayout(15, 15));
        page.setBorder(BorderFactory.createEmptyBorder(5, 30, 10, 30));

        // top: welcome text + logout
        welcomeLabel.setFont(new Font("Arial", Font.PLAIN, 15));
        JButton logoutButton = makeButton("Logout", controller::logout);
        JPanel top = new JPanel(new BorderLayout());
        top.add(welcomeLabel, BorderLayout.CENTER);
        top.add(logoutButton, BorderLayout.EAST);
        page.add(top, BorderLayout.NORTH);

        // role buttons + (student only) upcoming assignments
        modulesPanel.setBorder(BorderFactory.createTitledBorder("System Modules"));
        modulesPanel.setPreferredSize(new Dimension(0, 110));

        deadlinePanel.setBorder(BorderFactory.createTitledBorder(
            "Upcoming Assignments (select one, then press Submit Assignment)"));
        deadlineList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        deadlineList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) controller.openSubmitAssignment();   // double-click = submit
            }
        });
        deadlinePanel.add(new JScrollPane(deadlineList), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(deadlineStatus, BorderLayout.CENTER);
        bottom.add(makeButton("Refresh", controller::loadDeadlines), BorderLayout.EAST);
        deadlinePanel.add(bottom, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(15, 15));
        center.add(modulesPanel, BorderLayout.NORTH);
        center.add(deadlinePanel, BorderLayout.CENTER);
        page.add(center, BorderLayout.CENTER);

        return page;
    }

    private JButton makeButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> action.run());
        return button;
    }

    private JButton makeBigButton(String text, Runnable action) {
        JButton button = makeButton(text, action);
        button.setFont(new Font("Arial", Font.BOLD, 16));
        return button;
    }

    // ===================== METHODS USED BY THE CONTROLLER =====================

    // --- Switch pages ---

    public void showRoleButtons() {
        idField.setText("");
        passwordField.setText("");
        heading.setText("Welcome");
        setWindowSize(480, 420);
        setStatus("Choose how you want to log in.");
        pages.show(pagePanel, PAGE_ROLES);
    }

    public void showLoginForm(Role role) {
        formTitle.setText("Login as " + role.getLabel());
        idLabel.setText(role.getLabel() + " ID:");
        idField.setText("");
        passwordField.setText("");
        setStatus("Enter your ID and password.");
        pages.show(pagePanel, PAGE_FORM);
        idField.requestFocusInWindow();
    }

    /** Shows only the screens that the given role may open. */
    public void showDashboard(Role role, String userId, String userName) {
        welcomeLabel.setText("Welcome, " + userName + "  (" + role.getLabel() + " ID: " + userId + ")");
        heading.setText("Academic Management System");

        modulesPanel.removeAll();
        switch (role) {
            case TEACHER:
                modulesPanel.add(makeBigButton("Provide Feedback", controller::openProvideFeedback));
                modulesPanel.add(makeBigButton("Upload Course Material", controller::openUploadCourseMaterial));
                break;
            case STUDENT:
                modulesPanel.add(makeBigButton("View Academic Records", controller::openAcademicRecords));
                modulesPanel.add(makeBigButton("Submit Assignment", controller::openSubmitAssignment));
                break;
            case ADMIN:
                modulesPanel.add(makeBigButton("Manage Students", controller::openManageStudents));
                modulesPanel.add(makeBigButton("Manage Courses", controller::openManageCourses));
                modulesPanel.add(makeBigButton("Manage Teachers", controller::openManageTeachers));
                break;
        }
        modulesPanel.revalidate();
        modulesPanel.repaint();

        deadlinePanel.setVisible(role == Role.STUDENT);   // deadlines are for students only
        showDeadlines(java.util.Collections.emptyList());

        passwordField.setText("");
        setWindowSize(850, 600);
        setStatus("Logged in as " + role.getLabel() + ".");
        pages.show(pagePanel, PAGE_DASHBOARD);
    }

    // --- Read user input ---

    public String getIdInput()       { return idField.getText().trim(); }
    public char[] getPasswordInput() { return passwordField.getPassword(); }

    public AssignmentDeadline getSelectedDeadline() { return deadlineList.getSelectedValue(); }

    // --- Update the UI ---

    public void clearPassword() {
        passwordField.setText("");
        passwordField.requestFocusInWindow();
    }

    public void setBusy(boolean busy) {
        idField.setEnabled(!busy);
        passwordField.setEnabled(!busy);
        loginButton.setEnabled(!busy);
    }

    public void showDeadlines(List<AssignmentDeadline> items) {
        deadlineModel.clear();
        for (AssignmentDeadline item : items) {
            deadlineModel.addElement(item);
        }
    }

    public void setDeadlineStatus(String text) {
        deadlineStatus.setText(text);
    }

    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    private void setWindowSize(int width, int height) {
        setSize(width, height);
        setLocationRelativeTo(null);
    }

    // --- Dialogs ---

    public void showMessage(String msg) {
        JOptionPane.showMessageDialog(this, msg);
    }

    public void showError(String title, String msg) {
        JOptionPane.showMessageDialog(this, msg, title, JOptionPane.ERROR_MESSAGE);
    }

    // ===================== MAIN =====================

    public static void main(String[] args) {
        SwingUtilities.invokeLater(LoginScreen::new);
    }
}