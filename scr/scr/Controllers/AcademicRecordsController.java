package scr.Controllers;

import javax.swing.SwingWorker;

import scr.Model_classes.AcademicRecord;
import scr.Model_classes.User_Login.Role;
import scr.View.AcademicRecords;

import java.util.ArrayList;
import java.util.List;

// Coordinates View <-> Model. No SQL and no UI-building code here.
public class AcademicRecordsController {

    private static final String ALL_RECORDS = "All Records";

    private final AcademicRecords view;
    private final String studentId;

    private final List<AcademicRecord> currentRecords = new ArrayList<>();

    private boolean busy = false;
    private boolean updating = false;

    public AcademicRecordsController(AcademicRecords view, UserSession session) {
        if (session == null || !session.hasRole(Role.STUDENT)) {
            throw new IllegalArgumentException("Student access is required.");
        }
        this.view = view;
        this.studentId = session.getUserId();
    }

    public void init() {
        view.restrictToStudent(studentId);
        fetchRecords();
    }

    private String rootMessage(Throwable t) {
        Throwable cause = t;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        String msg = cause.getMessage();
        return (msg == null || msg.isEmpty()) ? cause.toString() : msg;
    }

    // ================= STUDENT LIST =================

    // ================= FETCH =================

    public void fetchRecords() {

        if (updating || busy) {
            return;
        }

        final String requestedStudentId = studentId;

        busy = true;
        view.setFetchEnabled(false);
        view.setStatus("Loading academic records...");

        new SwingWorker<List<AcademicRecord>, Void>() {

            @Override
            protected List<AcademicRecord> doInBackground() throws Exception {
                return AcademicRecord.findRecords(requestedStudentId); // Model
            }

            @Override
            protected void done() {
                try {
                    List<AcademicRecord> records = get();

                    currentRecords.clear();
                    currentRecords.addAll(records);

                    updating = true;
                    try {
                        List<String> ids = new ArrayList<>();
                        for (AcademicRecord r : currentRecords) {
                            ids.add(r.getRecordId());
                        }
                        view.setRecordIds(ids);
                    } finally {
                        updating = false;
                    }

                    showCgpa(requestedStudentId);
                    view.showRecords(currentRecords);

                    if (records.isEmpty()) {
                        view.setStatus(requestedStudentId.isEmpty()
                                ? "No academic records available."
                                : "No academic records found for student " + requestedStudentId + ".");
                    } else {
                        view.setStatus("Showing " + records.size() + " record(s) for "
                                + "student " + requestedStudentId + ".");
                    }

                } catch (Exception ex) {
                    currentRecords.clear();
                    view.showRecords(currentRecords);
                    view.setCgpa("Unavailable");
                    view.setStatus("Academic records could not be loaded.");
                    view.showError("Unable to load academic records.\n" + rootMessage(ex),
                            "Database Error");
                } finally {
                    busy = false;
                    view.setFetchEnabled(true);
                }
            }
        }.execute();
    }

    // ================= RECORD FILTER (no DB query) =================

    public void applyRecordFilter() {

        if (updating) {
            return;
        }

        String selected = view.getSelectedRecordId();

        if (selected == null || ALL_RECORDS.equals(selected)) {
            view.showRecords(currentRecords);
            return;
        }

        List<AcademicRecord> filtered = AcademicRecord.filterByRecordId(currentRecords, selected);
        view.showRecords(filtered);

        view.setStatus("Showing " + filtered.size() + " of " + currentRecords.size()
                + " record(s) - Record ID: " + selected);
    }

    // ================= CGPA =================

    private void showCgpa(String studentId) {

        if (studentId.isEmpty()) {
            view.setCgpa("Select a student");
            return;
        }

        double cgpa = AcademicRecord.calculateCgpa(currentRecords);   // Model rule

        view.setCgpa(cgpa < 0 ? "N/A" : String.format("%.2f", cgpa));
    }

    // ================= BACK =================

    public void goBack() {
        view.dispose();
    }
}