CREATE TABLE IF NOT EXISTS assignments (
    assignment_id INT NOT NULL AUTO_INCREMENT,
    title VARCHAR(100) NOT NULL,
    instructions TEXT NULL,
    deadline DATETIME NOT NULL,
    allowed_file_types VARCHAR(255) NOT NULL,
    max_file_size_mb DECIMAL(6,2) NOT NULL,
    allow_late BOOLEAN NOT NULL DEFAULT FALSE,
    course_id VARCHAR(100) NOT NULL,
    PRIMARY KEY (assignment_id),
    KEY idx_assignments_course_deadline (course_id, deadline)
);

CREATE TABLE IF NOT EXISTS assignment_submissions (
    submission_id INT NOT NULL AUTO_INCREMENT,
    assignment_id INT NOT NULL,
    student_id VARCHAR(100) NOT NULL,
    file_path VARCHAR(1024) NOT NULL,
    comment TEXT NULL,
    status VARCHAR(20) NOT NULL,
    submitted_at DATETIME NOT NULL,
    PRIMARY KEY (submission_id),
    UNIQUE KEY uq_assignment_student_submission (assignment_id, student_id),
    KEY idx_assignment_submissions_student (student_id)
);

INSERT IGNORE INTO assignments
    (assignment_id, title, instructions, deadline, allowed_file_types,
     max_file_size_mb, allow_late, course_id)
SELECT assignment_id, title, '', due_date,
       'pdf,doc,docx,ppt,pptx,xls,xlsx,csv,txt,zip,png,jpg,jpeg,mp4',
       25.00, FALSE, course_id
FROM assignment
WHERE due_date IS NOT NULL;

INSERT IGNORE INTO assignment_submissions
    (assignment_id, student_id, file_path, comment, status, submitted_at)
SELECT assignment_id, student_id, file_path, '', 'Submitted', submission_date
FROM student_submit_assignment
WHERE file_path IS NOT NULL AND submission_date IS NOT NULL;
