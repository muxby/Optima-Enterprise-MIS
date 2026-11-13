# Optima – Enterprise Administration & MIS

JavaFX desktop client with a Supabase (PostgreSQL) backend, built from Deliverable 4 (domain models,
SSDs) and Deliverable 5 (class diagram with GRASP patterns, design sequence diagrams) for UC-01 to UC-14.

## Quick start

1. Install JDK 17 or newer.
2. Double-click `run.bat` (or run `mvnw.cmd javafx:run`). The first run downloads Maven and the libraries.
3. The **Connect to Supabase** screen opens. Paste your project's Session pooler connection string and
   database password, choose **Test connection**, then **Create tables and sample data**.
4. Sign in with one of the demo accounts – password **`Optima@123`**.

Step-by-step instructions, where to find each value in Supabase, and a
troubleshooting table: **[docs/SUPABASE_SETUP.md](docs/SUPABASE_SETUP.md)**.

## Demo accounts

| Username    | Role                  | Screens |
|-------------|-----------------------|---------|
| `admin`     | System Administrator  | User Access (UC-01), Configuration (UC-02), Backup (UC-03) |
| `hr`        | HR Manager            | Employee Records (UC-04) |
| `itmanager` | IT Manager            | IT Assets (UC-05), Request Queue – IT tickets (UC-08) |
| `adminmgr`  | Admin Manager         | Request Queue (UC-08), Claims Processing – verification (UC-10), Petty Cash (UC-11), Inventory (UC-12), Announcements (UC-13) |
| `finance`   | Finance Manager       | Claims Processing – approval and payment (UC-10), Petty Cash (UC-11) |
| `executive` | Executive Management  | Announcements (UC-13), Reports (UC-14) |
| `zainab`, `omar` | Employee         | Meeting Rooms (UC-06), My Requests (UC-07), My Reimbursements (UC-09) |

Every role also has the self-service screens. Accounts created in the app get a temporary password
that must be changed at the first sign-in.

## How the screens work

* The sidebar shows only the screens the signed-in role may use.
* Every form has one main (blue) button. It checks the input, shows a short review of what will be
  saved, and saves when you confirm.
* The line under the page title reports the result: green when it worked, red with the reasons when
  it did not.
* Buttons that do not apply yet are disabled – for example **Pay from petty cash** stays disabled until
  a claim has been approved.
* Dates are shown and typed as `YYYY-MM-DD`; amounts are in PKR.

## Structure (follows the Deliverable 5 class diagram)

| Package             | Layer                      | Contents |
|---------------------|----------------------------|----------|
| `optima.ui`         | Presentation (Boundary)    | `BaseView` + one view per use case; the view methods are the SSD system operations |
| `optima.controller` | Application                | `UseCaseController` + one GRASP controller per use case |
| `optima.model`      | Entity classes             | Domain classes (Information Expert / Creator), `model.enums` |
| `optima.service`    | Services (Pure Fabrication)| `AuditLogger`, `PasswordService`, `SequenceGenerator`, `TransactionManager`, `ConfigurationManager`, notifications, `ReportBuilderFactory` |
| `optima.adapter`    | External system adapters   | Print service, biometric device, database backup, PDF / CSV exporters |
| `optima.dao`        | Persistence                | `Repository`, `JdbcRepository`, `DatabaseConnection`, `DatabaseSetup`, one DAO per aggregate |
| `optima.report`     | Reporting                  | `ReportBuilder` template method + six concrete builders |

## Differences from the design documents

* **Database:** the design names Oracle; this build uses Supabase PostgreSQL over JDBC. The backup
  adapter is `SupabaseBackupAdapter` (SQL export over JDBC) in place of `OracleDataPumpAdapter`; the
  controller depends only on `IDatabaseBackupService`.
* **Added because the use cases assume them:** sign-in with lock-out after five failed attempts and a
  forced password change (`LoginView`, `AuthenticationService`), a home screen for announcements and
  notifications, and a first-run connection screen.
* **Added so the flows are complete:** asset returns, petty-cash replenishment and reversal, claim
  rejection, account deactivate / reactivate / password reset, cancelling your own room booking, and
  restoring a backup.
* **Biometric device:** `BiometricDeviceAdapter` simulates the device (there is no hardware). Attendance
  figures in the reports come from the sample data.
* **Printing:** with `print.printer` empty in `config.properties`, vouchers and receipts are saved as PDF
  under `optima-files/` (the "printer offline" extension). Set it to a printer name or `default` to print.
* **Files:** attachments and receipts are copied to `optima-files/attachments` on the computer that
  uploads them; the database stores their details and path.

## Security

* Passwords are stored as salted PBKDF2-HMAC-SHA256 hashes.
* Row Level Security is switched on for every table without policies, so Supabase's public REST API
  cannot read Optima data; the desktop client connects with the database password.
* `config.properties` holds the database password and is excluded from git.
