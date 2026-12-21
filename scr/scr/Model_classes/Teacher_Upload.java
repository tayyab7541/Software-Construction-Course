package scr.Model_classes;

import scr.Database.DBConnection;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Teacher_Upload {

    // ---------- Given in the project schema ----------
    private static final String MATERIAL_TABLE = "course_material";
    private static final String MAT_CATEGORY_COL = "course_material_catagory";   // spelling as in the table
    private static final String MAT_DATE_COL = "upload_date";
    private static final String MAT_PATH_COL = "material_path";
    private static final String MAT_COURSE_COL = "course_id";

    // course(course_id, course_title, course_credits, semester, admin_id, teacher_id)
    private static final String COURSE_TABLE = "course";
    private static final String COURSE_ID_COL = "course_id";
    private static final String COURSE_NAME_COL = "course_title";
    private static final String COURSE_SEMESTER_COL = "semester";
    private static final String COURSE_TEACHER_COL = "teacher_id";

    private static final boolean SAVE_ASSIGNMENT_ROW = true;
    private static final int MAX_TITLE_LENGTH = 100;
    private static final String STUDENT_ALLOWED_TYPES =
            "pdf,doc,docx,ppt,pptx,xls,xlsx,csv,txt,zip,png,jpg,jpeg,mp4";
    private static final double STUDENT_MAX_FILE_SIZE_MB = 25.0;

    // ===================== DATABASE =====================

    private Connection getConnection() throws SQLException {
        Connection con = DBConnection.getConnection();
        if (con == null || con.isClosed()) {
            throw new SQLException("Database connection failed.");
        }
        return con;
    }

    private static void requireTeacherId(String teacherId) {
        if (teacherId == null || teacherId.trim().isEmpty()) {
            throw new IllegalArgumentException("An authenticated teacher ID is required.");
        }
    }

    /** Loads the distinct semesters of one teacher's courses. */
    public List<String> loadSemesters(String teacherId) throws Exception {
        List<String> list = new ArrayList<>();
        requireTeacherId(teacherId);

        String sql = "SELECT DISTINCT " + COURSE_SEMESTER_COL
                   + " FROM " + COURSE_TABLE
                   + " WHERE " + COURSE_SEMESTER_COL + " IS NOT NULL"
                   + " AND " + COURSE_TEACHER_COL + " = ?"
                   + " ORDER BY " + COURSE_SEMESTER_COL;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(rs.getString(COURSE_SEMESTER_COL));
                }
            }
        }
        return list;
    }

    /** Loads the courses of one semester for one teacher. */
    public List<Course> loadCourses(String teacherId, String semester) throws Exception {
        List<Course> list = new ArrayList<>();
        requireTeacherId(teacherId);

        String sql = "SELECT " + COURSE_ID_COL + ", " + COURSE_NAME_COL
                   + " FROM " + COURSE_TABLE
                   + " WHERE " + COURSE_SEMESTER_COL + " = ?"
                   + " AND " + COURSE_TEACHER_COL + " = ?"
                   + " ORDER BY " + COURSE_ID_COL;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, semester);
            ps.setString(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Course(rs.getString(COURSE_ID_COL), rs.getString(COURSE_NAME_COL)));
                }
            }
        }
        return list;
    }

    /** Loads the previously uploaded material of a course and category (newest first). */
    public List<MaterialItem> loadMaterial(String courseId, Category category, String teacherId)
            throws Exception {
        List<MaterialItem> list = new ArrayList<>();
        requireTeacherId(teacherId);

        String sql = "SELECT m." + MAT_PATH_COL + ", m." + MAT_DATE_COL
                   + " FROM " + MATERIAL_TABLE + " m JOIN " + COURSE_TABLE
                   + " c ON c." + COURSE_ID_COL + " = m." + MAT_COURSE_COL
                   + " WHERE m." + MAT_COURSE_COL + " = ? AND m." + MAT_CATEGORY_COL + " = ?"
                   + " AND c." + COURSE_TEACHER_COL + " = ?"
                   + " ORDER BY m." + MAT_DATE_COL + " DESC, m.course_material_id DESC";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, courseId);
            ps.setString(2, category.name());
            ps.setString(3, teacherId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String path = rs.getString(MAT_PATH_COL);
                    Timestamp uploaded = rs.getTimestamp(MAT_DATE_COL);

                    File file = new File(path == null ? "" : path);

                    list.add(new MaterialItem(
                        courseId,
                        category,
                        file.getName(),
                        path == null ? "" : path,
                        file.isFile() ? file.length() : -1,                 // -1 = file not found on disk
                        uploaded == null ? null : uploaded.toLocalDateTime(),
                        null,                                                // deadline is not stored in this table
                        null));
                }
            }
        }
        return list;
    }

    /** Saves all items in ONE transaction (all or nothing). */
    public void saveMaterial(List<MaterialItem> items, String teacherId) throws Exception {
        requireTeacherId(teacherId);
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("At least one material item is required.");
        }

        String materialSql = "INSERT INTO " + MATERIAL_TABLE
            + " (" + MAT_CATEGORY_COL + ", " + MAT_DATE_COL + ", " + MAT_PATH_COL + ", " + MAT_COURSE_COL + ")"
            + " VALUES (?, ?, ?, ?)";

        String assignmentSql = "INSERT INTO assignments "
                + "(title, instructions, deadline, allowed_file_types, max_file_size_mb, allow_late, course_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        String ownershipSql = "SELECT 1 FROM course WHERE course_id = ? AND "
                + COURSE_TEACHER_COL + " = ?";

        try (Connection con = getConnection()) {
            boolean originalAutoCommit = con.getAutoCommit();
            con.setAutoCommit(false);

            try {
                try (PreparedStatement ownership = con.prepareStatement(ownershipSql);
                     PreparedStatement material = con.prepareStatement(materialSql);
                     PreparedStatement assignment = con.prepareStatement(assignmentSql)) {

                    boolean hasAssignments = false;

                    for (MaterialItem item : items) {
                        ownership.setString(1, item.getCourseCode());
                        ownership.setString(2, teacherId);
                        try (ResultSet rs = ownership.executeQuery()) {
                            if (!rs.next()) {
                                throw new SQLException("You are not authorized to upload to this course.");
                            }
                        }

                        material.setString(1, item.getCategory().name());
                        material.setTimestamp(2, Timestamp.valueOf(item.getUploadedAt()));
                        material.setString(3, item.getStoredPath());
                        material.setString(4, item.getCourseCode());
                        material.addBatch();

                        if (SAVE_ASSIGNMENT_ROW
                                && item.getCategory() == Category.ASSIGNMENTS
                                && item.getDeadline() != null) {

                            assignment.setString(1, titleFrom(item.getFileName()));
                            assignment.setString(2, item.getInstructions());
                            assignment.setTimestamp(3, Timestamp.valueOf(item.getDeadline()));
                            assignment.setString(4, STUDENT_ALLOWED_TYPES);
                            assignment.setDouble(5, STUDENT_MAX_FILE_SIZE_MB);
                            assignment.setBoolean(6, false);
                            assignment.setString(7, item.getCourseCode());
                            assignment.addBatch();
                            hasAssignments = true;
                        }
                    }

                    material.executeBatch();

                    if (hasAssignments) {
                        assignment.executeBatch();
                    }
                }

                con.commit();

            } catch (SQLException ex) {
                con.rollback();
                throw ex;

            } finally {
                con.setAutoCommit(originalAutoCommit);
            }
        }
    }

    /** "Teacher receives a notification that files have been uploaded". */
    public void notifyTeacher(String teacherId, String message) throws Exception {
        // TODO: INSERT INTO your notifications table, or send an email
    }

    /** Assignment title = file name without its extension, shortened to fit. */
    private static String titleFrom(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String title = dot > 0 ? fileName.substring(0, dot) : fileName;
        return title.length() > MAX_TITLE_LENGTH ? title.substring(0, MAX_TITLE_LENGTH) : title;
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
        public static final Course PLACEHOLDER = new Course("", "-- Select Course --");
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
}