CREATE TABLE IF NOT EXISTS user_credentials (
    user_role VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id VARCHAR(100) NOT NULL,
    password_salt BINARY(16) NOT NULL,
    password_hash BINARY(32) NOT NULL,
    iterations INT UNSIGNED NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (user_role, user_id),
    CONSTRAINT chk_user_credentials_role
        CHECK (user_role IN ('STUDENT', 'TEACHER', 'ADMIN')),
    CONSTRAINT chk_user_credentials_iterations
        CHECK (iterations = 600000)
);
