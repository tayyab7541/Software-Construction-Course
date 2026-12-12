package scr.Controllers;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;

import scr.View.AcademicRecords;
import scr.View.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AcademicRecordsController {

    // Table: academic_record(record_id, gpa, status, student_id)
    private static final String TABLE = "academic_record";
    private static final String COL_RECORD = "record_id";
    private static final String COL_GPA = "gpa";
    private static final String COL_STATUS = "status";
    private static final String COL_STUDENT = "student_id";

    private static final String ALL_RECORDS = "All Records";
    private static final String ID_PATTERN = "[A-Za-z0-9_\\-./]{1,30}";

    private final AcademicRecords view;
    private final String initialStudentId;

    // Rows of the last fetch: {student_id, record_id, gpa, status}
    private final List<Object[]> currentRows = new ArrayList<>();

    private boolean busy = false;       // a fetch is running
    private boolean updating = false;   // combo boxes are being filled by code

    public AcademicRecordsController(AcademicRecords view, String studentId) {
        this.view = view;
        this.initialStudentId = studentId == null ? "" : studentId.trim();
    }

    // ================= INITIALIZATION =================

    public void init() {
        loadStudentIds();      // fills the student list
        fetchRecords();        // shows records by default
    }

    // ================= DATABASE CONNECTION =================

    // The Connection is intentionally NOT closed here: DBConnection normally
    // returns a shared connection, and closing it after one query breaks the
    // next one. Only statements/result sets are closed.
    private Connection getConnection() throws SQLException {

        Connection con = DBConnection.getConnection();

        if (con == null || con.isClosed()) {
            throw new SQLException("Database connection failed.");
        }

        return con;
    }

    // SwingWorker.get() wraps the real error in ExecutionException; unwrap it
    private String rootMessage(Throwable t) {

        Throwable cause = t;

        while (cause.getCause() != null) {
            cause = cause.getCause();
        }

        String msg = cause.getMessage();
        return (msg == null || msg.isEmpty()) ? cause.toString() : msg;
    }

    // ================= LOAD STUDENT LIST =================

    private void loadStudentIds() {

        // Show the starting student immediately, before the list arrives
        updating = true;
        view.getStudentBox().setSelectedItem(initialStudentId);
        updating = false;

        SwingWorker<List<String>, Void> worker = new SwingWorker<List<String>, Void>() {

            @Override
            protected List<String> doInBackground() throws Exception {

                List<String> ids = new ArrayList<>();

                String query =
                        "SELECT DISTINCT " + COL_STUDENT + " FROM " + TABLE +
                        " WHERE " + COL_STUDENT + " IS NOT NULL ORDER BY " + COL_STUDENT;

                Connection con = getConnection();

                try (PreparedStatement ps = con.prepareStatement(query);
                     ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {
                        ids.add(rs.getString(COL_STUDENT));
                    }
                }

                return ids;
            }

            @Override
            protected void done() {

                try {

                    List<String> ids = get();

                    // keep whatever the user has typed/selected meanwhile
                    String keep = view.getSelectedStudentId();

                    updating = true;

                    view.getStudentBox().removeAllItems();
                    view.getStudentBox().addItem("");          // blank = all students

                    for (String id : ids) {
                        view.getStudentBox().addItem(id);
                    }

                    view.getStudentBox().setSelectedItem(keep);

                } catch (Exception ex) {

                    // The list is only a convenience; typing an ID still works
                    view.getStatusLabel().setText(
                            "Could not load student list: " + rootMessage(ex)
                    );

                } finally {
                    updating = false;
                }
            }
        };

        worker.execute();
    }

    // ================= FETCH RECORDS =================

    // Called on open, on "Fetch Records", on picking a student, and on Enter
    public void fetchRecords() {

        if (updating || busy) {
            return;
        }

        final String studentId = view.getSelectedStudentId();

        // Validation: blank means "all students"; otherwise the ID must be well-formed
        if (!studentId.isEmpty() && !studentId.matches(ID_PATTERN)) {

            JOptionPane.showMessageDialog(
                    view,
                    "Invalid Student ID.\nUse letters, digits and _ - . / only (max 30 characters),\n"
                    + "or leave it blank to show all students.",
                    "Validation",
                    JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        busy = true;

        view.getFetchButton().setEnabled(false);
        view.getStatusLabel().setText("Loading academic records...");

        SwingWorker<List<Object[]>, Void> worker = new SwingWorker<List<Object[]>, Void>() {

            @Override
            protected List<Object[]> doInBackground() throws Exception {

                List<Object[]> rows = new ArrayList<>();

                String query =
                        "SELECT " + COL_STUDENT + ", " + COL_RECORD + ", " +
                        COL_GPA + ", " + COL_STATUS +
                        " FROM " + TABLE +
                        (studentId.isEmpty() ? "" : " WHERE " + COL_STUDENT + " = ?") +
                        " ORDER BY " + COL_STUDENT + ", " + COL_RECORD;

                Connection con = getConnection();

                try (PreparedStatement ps = con.prepareStatement(query)) {

                    if (!studentId.isEmpty()) {
                        ps.setString(1, studentId);
                    }

                    try (ResultSet rs = ps.executeQuery()) {

                        while (rs.next()) {

                            rows.add(new Object[]{
                                    rs.getString(COL_STUDENT),
                                    rs.getString(COL_RECORD),
                                    rs.getDouble(COL_GPA),
                                    rs.getString(COL_STATUS)
                            });
                        }
                    }
                }

                return rows;
            }

            @Override
            protected void done() {

                try {

                    List<Object[]> rows = get();

                    currentRows.clear();
                    currentRows.addAll(rows);

                    fillRecordFilter();
                    updateCgpa(studentId);
                    showRows(ALL_RECORDS);

                    if (rows.isEmpty()) {
                        view.getStatusLabel().setText(
                                studentId.isEmpty()
                                        ? "No academic records available."
                                        : "No academic records found for student " + studentId + "."
                        );
                    } else {
                        view.getStatusLabel().setText(
                                "Showing " + rows.size() + " record(s) for "
                                + (studentId.isEmpty() ? "all students." : "student " + studentId + ".")
                        );
                    }

                } catch (Exception ex) {

                    currentRows.clear();
                    view.getRecordsModel().setRowCount(0);
                    view.getCgpaField().setText("Unavailable");
                    view.getStatusLabel().setText("Academic records could not be loaded.");

                    JOptionPane.showMessageDialog(
                            view,
                            "Unable to load academic records.\n" + rootMessage(ex),
                            "Database Error",
                            JOptionPane.ERROR_MESSAGE
                    );

                } finally {

                    busy = false;
                    view.getFetchButton().setEnabled(true);
                }
            }
        };

        worker.execute();
    }

    // ================= RECORD ID FILTER =================

    // Fills the Record ID combo from the rows just fetched
    private void fillRecordFilter() {

        updating = true;

        try {

            view.getRecordBox().removeAllItems();
            view.getRecordBox().addItem(ALL_RECORDS);

            for (Object[] row : currentRows) {
                view.getRecordBox().addItem((String) row[1]);
            }

            view.getRecordBox().setSelectedItem(ALL_RECORDS);

        } finally {
            updating = false;
        }
    }

    // Called when the user picks a Record ID (no database query needed)
    public void applyRecordFilter() {

        if (updating) {
            return;
        }

        String selected = (String) view.getRecordBox().getSelectedItem();

        showRows(selected == null ? ALL_RECORDS : selected);
    }

    private void showRows(String recordFilter) {

        DefaultTableModel model = view.getRecordsModel();
        model.setRowCount(0);

        boolean all = ALL_RECORDS.equals(recordFilter);
        int shown = 0;

        for (Object[] row : currentRows) {

            if (all || recordFilter.equals(row[1])) {
                model.addRow(row);
                shown++;
            }
        }

        if (!all && !currentRows.isEmpty()) {
            view.getStatusLabel().setText(
                    "Showing " + shown + " of " + currentRows.size()
                    + " record(s) - Record ID: " + recordFilter
            );
        }
    }

    // ================= CGPA =================

    // CGPA is the average GPA of the fetched rows, shown only for one student
    private void updateCgpa(String studentId) {

        if (studentId.isEmpty()) {
            view.getCgpaField().setText("Select a student");
            return;
        }

        if (currentRows.isEmpty()) {
            view.getCgpaField().setText("N/A");
            return;
        }

        double sum = 0;

        for (Object[] row : currentRows) {
            sum += ((Number) row[2]).doubleValue();
        }

        view.getCgpaField().setText(String.format("%.2f", sum / currentRows.size()));
    }

    // ================= BACK BUTTON =================

    public void goBack() {
        view.dispose();
    }
}