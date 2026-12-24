# RealEstate360

**Real Estate Portfolio, Contract and Operations Management System**

CME 3401 Database Management Systems — Dokuz Eylül University, 2026–2027 Fall.

RealEstate360 is a web-based academic prototype for managing a rental property
portfolio across multiple real estate branches. It combines property, people,
contract, appointment and utility-bill management with SQL-based portfolio reports.
The interface is in English; the synthetic demonstration data represents İzmir,
Türkiye, and monetary values are in Turkish lira (TRY).

## Technology stack

| Component | Technology |
| --- | --- |
| Backend | Java 21 (compilation target), Spring Boot 4.2.0, Spring MVC |
| Data access | Spring JDBC / JdbcTemplate, explicit parameterized SQL |
| Database | PostgreSQL (e.g., Neon) |
| Frontend | Thymeleaf, Bootstrap 5.3.3, HTML, CSS, JavaScript |
| Build and tests | Maven Wrapper (configured Maven 3.10.1), JUnit |

## Getting started

**Requirements:** JDK 21, a PostgreSQL database (such as a free Neon instance),
and internet access for first-time Maven downloads and frontend CDN resources.
Maven is supplied through the Maven Wrapper; no separate Maven installation or
IntelliJ installation is required for Option B.

### 1. Database setup

1. Create a PostgreSQL database (for example, on [Neon](https://neon.tech/)).
2. Follow [database/README.md](database/README.md) to run the schema and seed
   scripts on your empty database.
3. In the `realestate360/` folder, copy `application-local.properties.example`
   to `application-local.properties`.
4. Open `realestate360/application-local.properties` and replace the placeholders
   with your own database credentials:

```properties
spring.datasource.url=jdbc:postgresql://YOUR_NEON_HOST/YOUR_DATABASE_NAME?sslmode=require&channel_binding=require
spring.datasource.username=YOUR_USERNAME
spring.datasource.password=YOUR_PASSWORD
```

> **Note:** Make sure `application-local.properties` stays in `.gitignore` so you
> never commit your database credentials to version control.

### 2. Run the application

First, clone the repository (or extract the ZIP) to a normal local folder (for
example, `C:\Projects`). Do not run it directly inside a compressed archive.

#### Option A — IntelliJ IDEA

1. Open IntelliJ IDEA and choose **File > Open**.
2. Select the `realestate360/` folder containing `pom.xml`; open it as a Maven
   project. If prompted, trust the project and wait for Maven synchronization.
3. Under **File > Project Structure > Project > SDK**, select JDK 21.
4. Under **Settings > Build, Execution, Deployment > Build Tools > Maven**,
   set **Maven home path** to **Bundled (Maven 3)**, as in the original project setup,
   and reload the Maven project. Alternatively, select **Use Maven Wrapper**
   (if available) to use the Maven version specified by this project's wrapper.
5. Open `src/main/java/com/deu/realestate360/Realestate360Application.java`.
6. Click the Run icon next to the `main` method. The working directory must be
   the `realestate360/` folder containing `pom.xml` and
   `application-local.properties`. Set it in **Run > Edit Configurations** if needed.
7. When Spring Boot starts, open <http://localhost:8080>.

#### Option B — PowerShell / Terminal (no IDE)

##### Windows JDK 21 setup (only if needed)

If Java 21 is not installed, open Command Prompt (CMD) and run:

```cmd
winget install --id EclipseAdoptium.Temurin.21.JDK --exact --source winget
```

Allow the installation to complete (administrator permission may be required).
Close and reopen CMD, then verify that both the Java runtime and compiler are
available:

```cmd
java -version
javac -version
echo %JAVA_HOME%
```

Both version commands should report Java 21. If `JAVA_HOME` is defined, it
should point to the full JDK 21 directory (not its `bin` directory or a JRE).
A JRE alone is not sufficient: Maven needs the JDK compiler. If Winget is
unavailable, download the Windows JDK 21 MSI from
[Eclipse Adoptium](https://adoptium.net/temurin/releases/?version=21) and enable
the PATH and `JAVA_HOME` options during installation.

If another Java installation is still selected, locate the installed JDK 21
folder in File Explorer. In CMD, from the project root, use the following
commands, replacing the example path with the actual JDK folder (the folder
containing `bin\javac.exe`):

```cmd
set "JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.13.1+2"
set "PATH=%JAVA_HOME%\bin;%PATH%"
java -version
javac -version
run.cmd
```

These `set` commands affect only the current CMD session; they do not change
system-wide settings. When Java 21 is already correctly configured, simply
double-click `run.cmd`. No separate Maven installation is required.

##### Start the application

From the repository root folder, open a terminal:

```powershell
cd realestate360
java -version
javac -version
.\mvnw.cmd spring-boot:run
```

Alternatively, double-click `run.cmd` in the project root, or run `.\run.cmd`
from PowerShell. It changes to the Maven project folder and starts the same
application.

Wait for Spring Boot to report that the application has started, then open
<http://localhost:8080>. Keep the terminal open while using the application;
press Ctrl+C to stop it. The first launch may take several minutes while
dependencies download. Subsequent launches reuse the local Maven cache.

On Linux/macOS, run `cd realestate360` and then `bash mvnw spring-boot:run`.

### Troubleshooting

- **Java not found / incorrect version:** install JDK 21 and ensure the
  terminal resolves that JDK (`JAVA_HOME` and `PATH`). See the Windows setup
  instructions above. IntelliJ's bundled runtime is not necessarily the JDK
  selected by PowerShell.
- **Cannot connect to the database:** verify your internet access, Neon endpoint,
  database name, username, and password in
  `realestate360/application-local.properties`. Make sure the file exists
  (copied from `application-local.properties.example`) and that you launch the
  app from the `realestate360/` directory. It is loaded by
  `src/main/resources/application.properties`.
- **Port 8080 already in use:** stop the existing application instance before
  starting another one. Do not run both IntelliJ and PowerShell simultaneously.
- **Windows cannot delete or write `target/`:** stop Spring Boot (Ctrl+C)
  or use IntelliJ's Stop button, then close processes that lock the build
  folder. If necessary, from `realestate360/` run
  `.\mvnw.cmd clean spring-boot:run`. No database reset is needed.
- **Dependencies cannot download:** check internet access, proxy/firewall
  settings, and the Maven error. Retry when connectivity is available.

### Optional automated tests

From `realestate360/`, run `.\mvnw.cmd test` (Windows) or
`bash mvnw test` (Linux/macOS). Testing is not a prerequisite for opening the
application. The team previously obtained 19 passing tests, with zero
failures, errors or skipped tests, on 22 December 2026. The database
installation and integrity/CRUD checks were also verified on a temporary
Neon branch. Use a disposable database for any manual destructive tests.

## Application features

| Module | Function |
| --- | --- |
| Properties | Search, sort, filter by district/rooms/status/rent/deposit, add and manage rental units |
| Branches & Buildings | Manage branches, buildings, building managers and dues |
| People | Maintain property owners, tenants and agents |
| Rental Contracts | Create contracts, manage statuses and synchronize property availability |
| Appointments | Schedule hourly viewing appointments and record status and feedback |
| Dues & Bills | Track utility bills and dues, payment status and outstanding balances |
| Reports & Analytics | Portfolio occupancy, rent statistics, revenues, deposits and relational reports |
| Property History | View a property's active tenant, contract history, viewing history and bill/payment history |

Select **View History** on any property row. The history page is read-only
with respect to domain records; overdue bills are a subset of unpaid bills.
Past-end active contracts are flagged for review and must be explicitly
updated, not automatically terminated by opening a page.

The **Live SQL Query Log** displays the latest 12 statements. It records SQL
templates without bound parameter values in the `query_log` table, rather
than exposing individual phone numbers or identity-number parameters.
This is a database-course demonstration feature, not a production audit system.

## Database design

The database contains 11 tables:

- `branch`, `building`, `building_manager`
- `property`, `property_owner`
- `agent`, `tenant`, `rental_contract`
- `viewing_appointment`, `utility_bill`, `query_log`

Foreign keys maintain relationships between the portfolio, people and
operations. A partial unique index prevents multiple active contracts for
one property. Deferred constraint triggers verify property/contract state
consistency at transaction completion. Appointment checks and indexes
enforce hourly slots between 09:00 and 18:00 inclusive and prevent conflicts
for the same agent, property or tenant among non-cancelled appointments.

Phase III also includes three PostgreSQL views and two stored procedures.
The application uses the available-property view in rental and viewing forms,
the active-contract and district views in analytics, and calls the procedures
when an active rental is closed or an unpaid bill is marked as paid.
The payment toggle can still revert a paid bill to unpaid, and contract
reactivation and historical-status changes retain their existing rules.
The floor and appointment-availability triggers validate additional writes.

The [database guide](database/README.md) is the authoritative setup sequence.
The three installation scripts and one optional read-only verification script
are included; prior mutation/rollback test files are not needed to run the project.

## Java architecture

The 13 production classes are organized by responsibility:

```text
com.deu.realestate360
├── Realestate360Application
├── controller/
│   ├── HomeController
│   ├── PropertyController
│   ├── StructureController
│   ├── PeopleController
│   ├── RentalContractController
│   ├── AppointmentController
│   └── BillController
├── service/
│   ├── DashboardViewService
│   ├── RentalService
│   └── SqlExecutor
└── util/
    ├── InputUtils
    └── DatabaseErrorFormatter
```

Controllers receive web requests and handle user feedback. DashboardViewService
builds shared page data and reports. RentalService shares contract/property
business rules, and SqlExecutor centralizes parameterized SQL and logging.
The utility classes handle input normalization and database error messages.
Constructors provide dependency injection. Transactional controller entry
points preserve the scope of the original multi-step operations.
SQL remains explicit rather than using an ORM, so the database operations
are directly inspectable.

## Repository contents

| Path | Contents |
| --- | --- |
| [Final report](report/RealEstate360_Group29_PhaseIII_Report.pdf) | Final English Phase III report |
| [realestate360/](realestate360/) | Maven project, Java source, config template, UI and JUnit tests |
| [database/](database/) | Three database setup scripts and one optional read-only verification script |
| [run.cmd](run.cmd) | Windows convenience launcher |

This is a localhost academic prototype, not an authenticated public application.
The supplied data is synthetic. Normal application actions change the connected
database; avoid destructive operations on shared data.

## Team

- Ahmed Necib Önder
- Resul Talha Kaynak
- Samet Can Aydın