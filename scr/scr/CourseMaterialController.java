package scr;

import scr.TeacherUploads.Category;
import scr.TeacherUploads.Course;
import scr.TeacherUploads.MaterialItem;

import javax.swing.SwingWorker;
import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;


public class CourseMaterialController {

    // ---------- Upload rules (change here if the policy changes) ----------
    public static final String[] ALLOWED_EXTENSIONS = {
        "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "csv", "txt",
        "zip", "png", "jpg", "jpeg", "mp4"
    };
    public static final long MAX_FILE_SIZE_BYTES = 25L * 1024 * 1024;   // 25 MB per file
    public static final int  MAX_FILES_PER_UPLOAD = 10;
    public static final int  MAX_INSTRUCTIONS_LENGTH = 500;

    // Folder where uploaded files are kept 
    private static final String STORAGE_ROOT = "course_material";

    // Given in the project schema:
    private static final String MATERIAL_TABLE = "course_material";
    private static final String MAT_CATEGORY_COL = "course_material_catagory";   // spelling as in the table
    private static final String MAT_DATE_COL = "upload_date";
    private static final String MAT_PATH_COL = "material_path";
    private static final String MAT_COURSE_COL = "course_id";

    // Given in the project schema:
    // course(course_id, course_title, course_credits, semester, admin_id, teacher_id)
    private static final String COURSE_TABLE = "course";
    private static final String COURSE_ID_COL = "course_id";
    private static final String COURSE_NAME_COL = "course_title";
    private static final String COURSE_TEACHER_COL = "teacher_id";

 
    private static final boolean SAVE_ASSIGNMENT_ROW = true;
    private static final int MAX_TITLE_LENGTH = 100;

    // Built once from the array above: O(1) extension check
    private static final Set<String> ALLOWED_SET = new HashSet<>(Arrays.asList(ALLOWED_EXTENSIONS));

    private final TeacherUploads view;
    private final String teacherId;

    // ---------- CAPTURED USER INPUT ----------
    private Course selectedCourse;                 // null until a course is chosen
    private Category selectedCategory;             // null until a category is chosen
    private LocalDateTime deadline;                // assignments only
    private String instructions = "";              // assignments only
    private final List<File> selectedFiles = new ArrayList<>();   // files in the preview list

    private boolean busy = false;                  // true while an upload is running

    // ---------- IN-MEMORY DATA ----------
    // Material already loaded from the database, keyed by "courseId|CATEGORY"
    private final Map<String, List<MaterialItem>> materialCache = new HashMap<>();

    public CourseMaterialController(TeacherUploads view, String teacherId) {
        this.view = view;
        this.teacherId = teacherId == null ? "" : teacherId.trim();
    }

    // ===================== STARTUP =====================

    /** Called by the view once the UI is fully built. */
    public void init() {
        List<Course> courses = Collections.emptyList();
        String error = null;

        try {
            courses = loadCoursesForTeacher(teacherId);
        } catch (Exception ex) {
            error = describe(rootCause(ex));
        }

        view.setCourses(courses);
        captureInput();
        refreshControls();

        if (error != null) {
            view.setStatus("Could not load courses.");
            view.showError("Database Error", "Could not load the courses: " + error);

        } else if (courses.isEmpty()) {
            view.setStatus(teacherId.isEmpty()
                ? "No courses found in the course table."
                : "No courses found for teacher \"" + teacherId + "\" (course.teacher_id).");

        } else {
            view.setStatus("Step 1: select a course. (" + courses.size() + " course(s) loaded)");
        }
    }

    // ===================== INPUT CAPTURE =====================

    /** Copies the current form values into the captured variables. */
    public void captureInput() {
        selectedCourse   = view.getSelectedCourse();
        selectedCategory = view.getSelectedCategory();
        instructions     = view.getInstructionsInput();

        Date picked = view.getDeadlineInput();
        deadline = picked == null
            ? null
            : LocalDateTime.ofInstant(picked.toInstant(), ZoneId.systemDefault());
    }

    // Getters so other classes can read the captured input
    public String getTeacherId()           { return teacherId; }
    public Course getSelectedCourse()      { return selectedCourse; }
    public Category getSelectedCategory()  { return selectedCategory; }
    public LocalDateTime getDeadline()     { return deadline; }
    public String getInstructions()        { return instructions; }
    public List<File> getSelectedFiles()   { return Collections.unmodifiableList(selectedFiles); }

    // ===================== EVENTS FROM THE VIEW =====================

    public void onCourseChanged() {
        view.resetCategory();
        view.setAssignmentPanelVisible(false);
        view.showMaterial(Collections.emptyList());
        clearPreview();
        captureInput();
        refreshControls();
        view.setStatus(selectedCourse == null
            ? "Step 1: select a course."
            : "Step 2: select a material category.");
    }

    public void onCategoryChanged() {
        clearPreview();
        captureInput();

        view.setAssignmentPanelVisible(selectedCategory == Category.ASSIGNMENTS);

        showCurrentMaterial();
        refreshControls();
        view.setStatus(selectedCategory == null
            ? "Step 2: select a material category."
            : "Step 3: choose the files to upload.");
    }

    // ===================== CHOOSING FILES (SRS steps 5-8) =====================

    public void chooseFilesFromComputer() {
        if (!requireCourseAndCategory()) return;

        File[] chosen = view.askFilesFromComputer();   // empty if the teacher cancelled the dialog
        if (chosen.length > 0) {
            addToPreview(Arrays.asList(chosen));
        }
    }

    public void chooseFilesFromCloud() {
        if (!requireCourseAndCategory()) return;

        try {
            List<File> files = fetchFilesFromCloudStorage();   // cloud hook
            if (files == null || files.isEmpty()) {
                view.showMessage("No files were selected from cloud storage.");
            } else {
                addToPreview(files);
            }
        } catch (Exception ex) {
            view.showError("Cloud Storage Error", "Could not get files from cloud storage: " + describe(ex));
        }
    }

    /** Checks each candidate file and adds the valid ones to the preview (step 8). */
    private void addToPreview(List<File> candidates) {
        StringBuilder problems = new StringBuilder();

        for (File candidate : candidates) {
            if (selectedFiles.size() >= MAX_FILES_PER_UPLOAD) {
                problems.append("- Only ").append(MAX_FILES_PER_UPLOAD)
                        .append(" files can be uploaded at once; the rest were skipped.\n");
                break;
            }

            File file = candidate.getAbsoluteFile();
            if (selectedFiles.contains(file)) {
                problems.append("- ").append(file.getName()).append(": already selected\n");
                continue;
            }

            String problem = checkFile(file);
            if (problem != null) {
                problems.append("- ").append(file.getName()).append(": ").append(problem).append('\n');
                continue;
            }
            selectedFiles.add(file);
        }

        view.showPreview(selectedFiles);
        refreshControls();

        if (problems.length() > 0) {
            view.showError("Some files were not added", problems.toString());
        }
        if (!selectedFiles.isEmpty()) {
            view.setStatus("Step 4: check the preview, then press Confirm Upload.");
        }
    }

    /** "Remove Selected" button: takes the highlighted files out of the preview. */
    public void removeSelectedFromPreview() {
        List<File> toRemove = view.getSelectedPreviewFiles();
        if (toRemove.isEmpty()) {
            view.showMessage("Please select the file(s) to remove from the preview.");
            return;
        }
        selectedFiles.removeAll(toRemove);
        view.showPreview(selectedFiles);
        refreshControls();
    }

    /** "Cancel" button nothing is uploaded or saved. */
    public void cancelUpload() {
        clearPreview();
        view.resetAssignmentFields();
        captureInput();
        refreshControls();
        view.setStatus("Upload cancelled. Nothing was saved.");
    }

    // ===================== OPENING OLD FILES  =====================

    /** Opens the highlighted, previously uploaded file with the computer's default program. */
    public void openSelectedMaterial() {
        MaterialItem item = view.getSelectedMaterial();
        if (item == null) {
            view.showMessage("Please select an uploaded file first.");
            return;
        }

        File file = new File(item.getStoredPath());
        if (!file.isFile()) {
            view.showError("File Not Found", "The file \"" + item.getFileName() + "\" could not be found.");
            return;
        }

        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                view.showError("Cannot Open File", "Opening files is not supported on this computer.");
                return;
            }
            Desktop.getDesktop().open(file);
        } catch (IOException ex) {
            view.showError("Cannot Open File", "The file could not be opened: " + describe(ex));
        }
    }

    // ===================== CONFIRM UPLOAD (SRS steps 9-10) =====================

    /** "Confirm Upload" button: validates everything, then uploads in the background. */
    public void confirmUpload() {
        if (busy) return;   // ignore double clicks

        captureInput();
        if (!validateUpload()) return;

        boolean isAssignment = selectedCategory == Category.ASSIGNMENTS;
        startUpload(selectedCourse, selectedCategory, new ArrayList<>(selectedFiles),
                    isAssignment ? deadline : null,
                    isAssignment ? instructions : null);
    }

    /** Validates the captured input. Returns true if everything is correct. */
    private boolean validateUpload() {

        if (!requireCourseAndCategory()) return false;

        if (selectedFiles.isEmpty()) {
            view.showMessage("Please choose at least one file to upload.");
            return false;
        }

        // Files may have been moved or edited since they were previewed: check them again
        List<File> invalid = new ArrayList<>();
        StringBuilder problems = new StringBuilder();
        for (File file : selectedFiles) {
            String problem = checkFile(file);
            if (problem != null) {
                invalid.add(file);
                problems.append("- ").append(file.getName()).append(": ").append(problem).append('\n');
            }
        }
        if (!invalid.isEmpty()) {
            selectedFiles.removeAll(invalid);
            view.showPreview(selectedFiles);
            refreshControls();
            view.showError("Invalid Files", "These files were removed from the preview:\n" + problems);
            return false;
        }

        if (selectedCategory == Category.ASSIGNMENTS) {
            if (deadline == null || !deadline.isAfter(LocalDateTime.now())) {
                view.showError("Invalid Deadline", "The assignment deadline must be a date and time in the future.");
                return false;
            }
            if (instructions.length() > MAX_INSTRUCTIONS_LENGTH) {
                view.showError("Instructions Too Long",
                    "Instructions can have at most " + MAX_INSTRUCTIONS_LENGTH + " characters.");
                return false;
            }
        }
        return true;
    }

    /** Shows a message and returns false when the course or category is still missing. */
    private boolean requireCourseAndCategory() {
        if (selectedCourse == null) {
            view.showMessage("Please select a course first.");
            return false;
        }
        if (selectedCategory == null) {
            view.showMessage("Please select a material category first.");
            return false;
        }
        return true;
    }

    /** Returns a short problem description for an invalid file, or null if the file is fine. */
    private String checkFile(File file) {
        if (!file.isFile() || !file.canRead()) {
            return "the file cannot be read";
        }
        String extension = extensionOf(file.getName());
        if (!ALLOWED_SET.contains(extension)) {
            return extension.isEmpty()
                ? "files without an extension are not allowed"
                : "file type ." + extension + " is not allowed";
        }
        long size = file.length();
        if (size == 0) {
            return "the file is empty";
        }
        if (size > MAX_FILE_SIZE_BYTES) {
            return "larger than " + (MAX_FILE_SIZE_BYTES / (1024 * 1024)) + " MB ("
                + TeacherUploads.formatSize(size) + ")";
        }
        return null;
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase();
    }

    // ===================== BACKGROUND UPLOAD =====================

    private void startUpload(final Course course, final Category category, final List<File> files,
                             final LocalDateTime itemDeadline, final String itemInstructions) {
        busy = true;
        refreshControls();
        view.setStatus("Uploading " + files.size() + " file(s)...");

        new SwingWorker<List<MaterialItem>, Void>() {

            private volatile boolean teacherNotified = false;

            @Override
            protected List<MaterialItem> doInBackground() throws Exception {
                List<Path> copied = new ArrayList<>();   // remembered so they can be undone on failure
                try {
                    Path folder = Paths.get(STORAGE_ROOT, safeName(course.getCode()),
                                            category.name().toLowerCase());
                    Files.createDirectories(folder);

                    LocalDateTime now = LocalDateTime.now();
                    List<MaterialItem> items = new ArrayList<>();

                    for (File file : files) {
                        Path target = uniqueTarget(folder, file.getName());
                        Files.copy(file.toPath(), target);
                        copied.add(target);
                        items.add(new MaterialItem(course.getCode(), category, target.getFileName().toString(),
                            target.toString(), Files.size(target), now, itemDeadline, itemInstructions));
                    }

                    saveMaterialToDatabase(items);   // one transaction for all files

                    // The upload already succeeded; a failed notification must not undo it
                    try {
                        notifyTeacher(teacherId, files.size() + " file(s) were uploaded to "
                            + course + " > " + category.getLabel() + ".");
                        teacherNotified = true;
                    } catch (Exception ignored) {
                        teacherNotified = false;
                    }
                    return items;

                } catch (Exception ex) {
                    for (Path path : copied) {           // undo: leave no orphan files behind
                        try { Files.deleteIfExists(path); } catch (IOException ignored) { }
                    }
                    throw ex;
                }
            }

            @Override
            protected void done() {   // runs on the screen thread
                busy = false;
                try {
                    List<MaterialItem> items = get();

                    // the files are now available under the selected category
                    List<MaterialItem> cached = materialCache.get(cacheKey(course, category));
                    if (cached != null) cached.addAll(0, items);   // newest first, like the database order

                    clearPreview();
                    view.resetAssignmentFields();
                    captureInput();
                    showCurrentMaterial();

                    view.showMessage(items.size() + " file(s) uploaded successfully to "
                        + category.getLabel() + ".\n"
                        + (teacherNotified
                            ? "A notification has been sent to you."
                            : "The notification could not be sent right now."));
                    view.setStatus("Upload complete.");

                } catch (ExecutionException ex) {
                    // error message; the previously uploaded material stays displayed
                    view.showError("Upload Failed", "The files could not be uploaded. Nothing was saved.\n"
                        + describe(rootCause(ex)));
                    view.setStatus("Upload failed. You can try again.");

                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                refreshControls();
            }
        }.execute();
    }

    /** Returns a path in "folder" that does not exist yet: report.pdf, report(1).pdf, report(2).pdf ... */
    private static Path uniqueTarget(Path folder, String fileName) {
        Path target = folder.resolve(fileName);
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String extension = dot > 0 ? fileName.substring(dot) : "";

        int counter = 1;
        while (Files.exists(target)) {
            target = folder.resolve(base + "(" + counter++ + ")" + extension);
        }
        return target;
    }

    /** Keeps only characters that are safe in a folder name. */
    private static String safeName(String text) {
        return text.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    // ===================== HELPERS =====================

    /** Empties the preview list (and the captured file list). */
    private void clearPreview() {
        selectedFiles.clear();
        view.showPreview(selectedFiles);
    }

    /** Tells the view which controls to enable, based on the current state. */
    private void refreshControls() {
        view.setControlStates(selectedCourse != null, selectedCategory != null,
                              !selectedFiles.isEmpty(), busy);
    }

    /** Shows the previously uploaded material of the selected course and category. */
    private void showCurrentMaterial() {
        if (selectedCourse == null || selectedCategory == null) {
            view.showMaterial(Collections.emptyList());
        } else {
            view.showMaterial(materialFor(selectedCourse, selectedCategory));
        }
    }

    /** Returns the material from memory, loading it from the database only the first time. */
    private List<MaterialItem> materialFor(Course course, Category category) {
        String key = cacheKey(course, category);
        List<MaterialItem> list = materialCache.get(key);
        if (list == null) {
            try {
                list = new ArrayList<>(loadMaterialFromDatabase(course.getCode(), category));
            } catch (Exception ex) {
                view.showError("Database Error",
                    "Could not load the previously uploaded material: " + describe(ex));
                return Collections.emptyList();   // not cached, so the next attempt loads it again
            }
            materialCache.put(key, list);
        }
        return list;
    }

    private static String cacheKey(Course course, Category category) {
        return course.getCode() + "|" + category.name();
    }

    private static Throwable rootCause(Throwable t) {
        Throwable cause = t;
        while (cause != null && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    /** A readable message for any error*/
    private static String describe(Throwable t) {
        if (t == null) return "unknown error";
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }

    // ===================== DATABASE =====================

    private Connection getConnection() throws SQLException {
        Connection con = DBConnection.getConnection();
        if (con == null || con.isClosed()) {
            throw new SQLException("Database connection failed.");
        }
        return con;
    }

 
    private List<Course> loadCoursesForTeacher(String teacherId) throws Exception {
        List<Course> list = new ArrayList<>();

        boolean allCourses = teacherId == null || teacherId.isEmpty();

        String sql = "SELECT " + COURSE_ID_COL + ", " + COURSE_NAME_COL
                   + " FROM " + COURSE_TABLE
                   + (allCourses ? "" : " WHERE " + COURSE_TEACHER_COL + " = ?")
                   + " ORDER BY " + COURSE_ID_COL;

        Connection con = getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            if (!allCourses) {
                ps.setString(1, teacherId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Course(rs.getString(COURSE_ID_COL), rs.getString(COURSE_NAME_COL)));
                }
            }
        }
        return list;
    }

   
    private List<MaterialItem> loadMaterialFromDatabase(String courseId, Category category) throws Exception {
        List<MaterialItem> list = new ArrayList<>();

        String sql = "SELECT " + MAT_PATH_COL + ", " + MAT_DATE_COL
                   + " FROM " + MATERIAL_TABLE
                   + " WHERE " + MAT_COURSE_COL + " = ? AND " + MAT_CATEGORY_COL + " = ?"
                   + " ORDER BY " + MAT_DATE_COL + " DESC, course_material_id DESC";

        Connection con = getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, courseId);
            ps.setString(2, category.name());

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

    
    private void saveMaterialToDatabase(List<MaterialItem> items) throws Exception {

        String materialSql = "INSERT INTO " + MATERIAL_TABLE
            + " (" + MAT_CATEGORY_COL + ", " + MAT_DATE_COL + ", " + MAT_PATH_COL + ", " + MAT_COURSE_COL + ")"
            + " VALUES (?, ?, ?, ?)";

        String assignmentSql = "INSERT INTO assignment (title, due_date, course_id) VALUES (?, ?, ?)";

        Connection con = getConnection();
        boolean originalAutoCommit = con.getAutoCommit();
        con.setAutoCommit(false);

        try {
            try (PreparedStatement material = con.prepareStatement(materialSql);
                 PreparedStatement assignment = con.prepareStatement(assignmentSql)) {

                boolean hasAssignments = false;

                for (MaterialItem item : items) {

                    material.setString(1, item.getCategory().name());
                    material.setTimestamp(2, Timestamp.valueOf(item.getUploadedAt()));
                    material.setString(3, item.getStoredPath());
                    material.setString(4, item.getCourseCode());
                    material.addBatch();

                    if (SAVE_ASSIGNMENT_ROW
                            && item.getCategory() == Category.ASSIGNMENTS
                            && item.getDeadline() != null) {

                        assignment.setString(1, titleFrom(item.getFileName()));
                        assignment.setTimestamp(2, Timestamp.valueOf(item.getDeadline()));
                        assignment.setString(3, item.getCourseCode());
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

    /** Assignment title = file name without its extension, shortened to fit. */
    private static String titleFrom(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String title = dot > 0 ? fileName.substring(0, dot) : fileName;
        return title.length() > MAX_TITLE_LENGTH ? title.substring(0, MAX_TITLE_LENGTH) : title;
    }


    /** "Teacher receives a notification that files have been uploaded". */
    private void notifyTeacher(String teacherId, String message) throws Exception {
        // TODO: INSERT INTO your notifications table, or send an email
    }

    
    private List<File> fetchFilesFromCloudStorage() throws Exception {
        return Collections.emptyList();   //Todo: connect your cloud provider here
    }
}