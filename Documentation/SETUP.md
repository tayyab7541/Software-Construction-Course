# Application setup

## Database configuration

The application reads `QAU_DB_URL`, `QAU_DB_USER`, and `QAU_DB_PASSWORD` from
the process environment. It no longer contains a default database username or
password. Configure a dedicated MySQL account with only the permissions needed
by the application; do not use `root`.

For a local development database in PowerShell:

```powershell
$env:QAU_DB_URL = "jdbc:mysql://localhost:3306/qau_student_management"
$env:QAU_DB_USER = "qau_app"
$env:QAU_DB_PASSWORD = "<locally configured password>"
```

For a database accessed over a network, configure MySQL TLS certificate
verification in the JDBC URL (for example `sslMode=VERIFY_IDENTITY`) and use a
trusted server certificate.

Apply [`../database/migrations/001_user_credentials.sql`](../database/migrations/001_user_credentials.sql)
and [`../database/migrations/002_assignments_and_submissions.sql`](../database/migrations/002_assignments_and_submissions.sql)
to the application database before starting the application. The assignment
migration copies legacy `assignment` and `student_submit_assignment` rows into
the unified tables while preserving assignment IDs.

## Provision account passwords

Existing email addresses and admin secret codes are no longer accepted as
passwords. Provision a separate password for each existing account from a
terminal with hidden-input support:

```powershell
java -cp "out;lib\mysql-connector-j-26.10.0.jar" `
  scr.Model_classes.CredentialProvisioner STUDENT <student-id>
```

Use `TEACHER` or `ADMIN` for the other account types. Passwords must be 12-128
characters. The utility stores a random-salt PBKDF2-HMAC-SHA-256 hash and does
not accept passwords as command-line arguments. Run it again to reset a
credential.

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

Run the password-hashing regression check with:

```powershell
javac -d .\out .\scr\scr\Model_classes\PasswordHasher.java .\tests\PasswordHasherTest.java
java -cp .\out PasswordHasherTest
```

This is a desktop application that connects directly to MySQL. Client-side
role checks improve access control within the UI, but cannot protect database
credentials from a user who controls the client machine. For deployment to
untrusted clients, put database access behind a trusted server/API and enforce
authorization there as well.
