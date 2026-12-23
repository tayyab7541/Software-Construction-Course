# Application setup

## Database configuration

For the original local setup, the application connects to
`jdbc:mysql://localhost:3306/qau_student_management` as MySQL user `root` with
an empty password. This is only suitable for a local coursework demonstration.
If your MySQL installation uses different settings, edit the `LOCAL_URL`,
`LOCAL_USER`, and `LOCAL_PASSWORD` defaults in
[`../scr/scr/Database/DBConnection.java`](../scr/scr/Database/DBConnection.java).
The optional `QAU_DB_URL`, `QAU_DB_USER`, and `QAU_DB_PASSWORD` environment
variables override those local defaults.

To configure the optional environment overrides in PowerShell:

```powershell
$env:QAU_DB_URL = "jdbc:mysql://localhost:3306/qau_student_management"
$env:QAU_DB_USER = "qau_app"
$env:QAU_DB_PASSWORD = "<locally configured password>"
```

Do not use the local root-account defaults for a networked or production
database. Use a restricted database account and TLS certificate verification.

Apply [`../database/migrations/002_assignments_and_submissions.sql`](../database/migrations/002_assignments_and_submissions.sql)
to the application database before using assignment features. It copies legacy
`assignment` and `student_submit_assignment` rows into the unified tables while
preserving assignment IDs.

Apply [`../database/migrations/003_course_material_auto_increment.sql`](../database/migrations/003_course_material_auto_increment.sql)
to ensure each uploaded course-material row receives a unique primary key.

## Login credentials

The login reads the `password` column in the selected role's account table.
Set each account's password in MySQL. The admin student-management screen
requires a password when creating a student and can change it when updating a
student. Passwords are stored as plain text as requested; this is unsafe and
should only be used with a local coursework database, never real or sensitive
accounts.

Before opening Manage Students or Manage Courses, administrators must enter
the matching `admin.secret_code`. New courses are automatically associated
with the signed-in administrator's `admin_id`. Manage Teachers is also
restricted to administrators and associates new teacher records with the
signed-in administrator.

## Build and launch

From the project root in PowerShell:

```powershell
$sources = Get-ChildItem .\scr\scr -Filter *.java -Recurse |
  ForEach-Object { $_.FullName }
javac -cp ".\lib\mysql-connector-j-26.10.0.jar" -d .\out $sources
java -cp ".\out;.\lib\mysql-connector-j-26.10.0.jar" scr.View.LoginScreen
```

The compatibility entry point `scr.View.MainDashboard` also starts the login
screen. Feature screens require a session created by a successful login.

This is a desktop application that connects directly to MySQL. Client-side
role checks improve access control within the UI, but cannot protect database
credentials from a user who controls the client machine. For deployment to
untrusted clients, put database access behind a trusted server/API and enforce
authorization there as well.
