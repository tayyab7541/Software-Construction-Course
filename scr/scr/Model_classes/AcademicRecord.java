package scr.Model_classes;

import scr.Database.DBConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// Model: one academic record + business rules + database access
// Table: academic_record(record_id, gpa, status, student_id)
public class AcademicRecord {

    public static final String ID_PATTERN = "[A-Za-z0-9_\\-./]{1,30}";

    private static final String TABLE = "academic_record";
    private static final String COL_RECORD = "record_id";
    private static final String COL_GPA = "gpa";
    private static final String COL_STATUS = "status";
    private static final String COL_STUDENT = "student_id";

    private final String studentId;
    private final String recordId;
    private final double gpa;
    private final String status;

    public AcademicRecord(String studentId, String recordId, double gpa, String status) {
        this.studentId = studentId;
        this.recordId = recordId;
        this.gpa = gpa;
        this.status = status;
    }

    public String getStudentId() { return studentId; }
    public String getRecordId()  { return recordId; }
    public double getGpa()       { return gpa; }
    public String getStatus()    { return status; }

    // Row format used by the table: {student_id, record_id, gpa, status}
    public Object[] toRow() {
        return new Object[]{studentId, recordId, gpa, status};
    }

    // ================= BUSINESS RULES =================

    // Student records are always scoped to one well-formed ID.
    public static boolean isValidStudentId(String id) {
        return id != null && !id.isEmpty() && id.matches(ID_PATTERN);
    }

    // CGPA = average GPA of the given records; -1 if there are none
    public static double calculateCgpa(List<AcademicRecord> records) {
        if (records == null || records.isEmpty()) {
            return -1;
        }
        double sum = 0;
        for (AcademicRecord r : records) {
            sum += r.getGpa();
        }
        return sum / records.size();
    }

    public static List<AcademicRecord> filterByRecordId(List<AcademicRecord> records, String recordId) {
        List<AcademicRecord> result = new ArrayList<>();
        for (AcademicRecord r : records) {
            if (r.getRecordId().equals(recordId)) {
                result.add(r);
            }
        }
        return result;
    }

    // ================= DATABASE ACCESS =================

    // Each operation owns and closes its database connection.
    private static Connection getConnection() throws SQLException {
        Connection con = DBConnection.getConnection();
        if (con == null || con.isClosed()) {
            throw new SQLException("Database connection failed.");
        }
        return con;
    }

    public static List<AcademicRecord> findRecords(String studentId) throws SQLException {
        if (!isValidStudentId(studentId)) {
            throw new IllegalArgumentException("A valid student ID is required.");
        }

        String query =
                "SELECT " + COL_STUDENT + ", " + COL_RECORD + ", " + COL_GPA + ", " + COL_STATUS +
                " FROM " + TABLE + " WHERE " + COL_STUDENT + " = ?" +
                " ORDER BY " + COL_STUDENT + ", " + COL_RECORD;

        List<AcademicRecord> list = new ArrayList<>();

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(query)) {

            ps.setString(1, studentId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AcademicRecord(
                            rs.getString(COL_STUDENT),
                            rs.getString(COL_RECORD),
                            rs.getDouble(COL_GPA),
                            rs.getString(COL_STATUS)));
                }
            }
        }

        return list;
    }

}