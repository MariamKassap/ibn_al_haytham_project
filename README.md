# Smart University Management System — Java OOP 3 Project

A mini student portal (like the Ibn Al-Haytham site) built for the **Java Integrated Project** spec:
**GUI (JavaFX) • Database (MySQL + JDBC) • Networking (TCP sockets) • Multithreading**.

```
JavaFX client  ──(TCP socket, port 5050)──▶  Java server (thread pool)  ──(JDBC)──▶  MySQL
 src/client                                    src/server                            database/schema.sql
                    src/model  ← shared by client and server
```

Contents
1. [How to run](#1-how-to-run)
2. [Change log — everything that was done to the project](#2-change-log)
3. [Every file and the spec requirement it covers](#3-every-file-and-the-spec-requirement-it-covers)
4. [The protocol — all commands](#4-the-protocol--all-commands)
5. [Spec checklist](#5-spec-checklist)

---

## 1. How to run

**Setup (already done on this laptop):**
1. JDK 25 + JavaFX SDK 27 installed, MySQL 8 service (`MySQL80`) running.
2. MySQL driver in `lib/mysql-connector-j-26.10.0.jar`.
3. `database/schema.sql` executed (MySQL Workbench: File → Open SQL Script → ⚡). It recreates the database every time you run it.
4. Copy `db.properties.example` to `db.properties` and put your own MySQL password in it (`db.properties` is not on GitHub).

**Two versions on GitHub:** `main` = this simplified version. `first-version` = the first (layered) version — `git checkout first-version` to use it, and run its own `database/schema.sql` (it has the extra `audit_log` table).

**Run** — in a VS Code terminal inside the project folder:
```powershell
./run.ps1 server      # terminal 1 — keep it open, it IS the server
./run.ps1 client      # terminal 2 — run again for more users at the same time
./run.ps1 test        # optional — last-seat test (server must be running)
```
Or VS Code **Run and Debug** (Ctrl+Shift+D): `1) Run Server`, then `2) Run Client (JavaFX)`.

If PowerShell refuses the script, run once: `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`.
"Address already in use" = a server is already running on port 5050; close it first.

**Test accounts (password `1234`):**

| Username | Role |
|---|---|
| `admin` | Admin |
| `dr.sara`, `dr.omar` | Instructors |
| `ahmed`, `mona`, `youssef` | Students |

"Computer Networks" has only 2 seats — good for showing "Sorry, this course is full".

---

## 2. Change log

Everything that was done to the project, in order.

### Step 1 — Environment checked
- Found the project folder `D:\OOP-Project` (was empty).
- Found installed: JDK 25, JavaFX SDK 27 (`C:\Users\Tweety\openjfx-27.0.1_windows-x64_bin-sdk`), MySQL 8 + Workbench, VS Code Java extensions.

### Step 2 — Team plan written
- Added `TEAM_PLAN.md`: how to split the project on 4 members (GUI, Database, Networking, Integration/Testing), what each one owns, and a 4-week timeline (spec §11).

### Step 3 — First version built (layered version)
- Database schema + sample data, server with DAO classes, a shared `common` package (Protocol / Request / Response), JavaFX client with views.
- Added `.vscode/settings.json`, `.vscode/launch.json`, `run.ps1`, `db.properties`.

### Step 4 — MySQL driver downloaded
- Downloaded `mysql-connector-j-26.10.0.jar` from Maven Central into `lib/` and checked its SHA-1 checksum against the official one.

### Step 5 — Port changed 5000 → 5050
- Port 5000 is already used by Windows on this laptop, so the server port was changed to **5050** (in `db.properties` by you, then in the client and the test to match).

### Step 6 — Database created and everything tested
- Ran `schema.sql` in MySQL, started the server, tested every operation of every role through the socket (all passed), and ran the last-seat test (exactly 1 of 10 students got the seat).

### Step 7 — Explanation PDF
- Added `docs/Project_Explanation.html` and `docs/Project_Explanation.pdf` (21 pages): each spec requirement and how it was done.
- ⚠️ This PDF describes the **first (layered) version**. It was not regenerated after Step 8.

### Step 8 — Project simplified (current version)
Rewritten into an easier structure (close to a Laravel-style controllers / models layout) so the team can understand and explain it quickly. **Same features, same spec requirements.**

| Before (first version) | After (current version) |
|---|---|
| 25 files, ~2300 lines | 15 files, ~1850 lines |
| `common/Protocol`, `Request`, `Response` (binary rows) | Plain text lines: `COMMAND;value` → `OK;message` / `ERROR;message` |
| `server/db/` with 7 classes (DAOs, Validation, BusinessException) | `server/ClientHandler.java` holds the SQL methods directly |
| `ServerMain`, `PasswordUtil`, `DBConnection` | `Server`, `DatabaseConnection` (with `hash()`) |
| Client views: `LoginView`, `StudentView`, ... + `Async`, `Session`, `UI` | `LoginController`, `StudentController`, `InstructorController`, `AdminController`, `ClientConnection`, `UIHelper` |
| Tables of `String[]` | Tables of model objects (`Course`, `Enrollment`, ...) using `PropertyValueFactory` |
| No model classes | `model/`: `User`, `Student extends User`, `Instructor extends User`, `Course`, `Enrollment` |
| Admin add/edit in pop-up dialogs | Admin: table on top + form under it (Add / Update / Delete / Clear) |
| Course details in a dialog with a Register button | Details in an `Alert`, Register button in the table screen |
| Server address field on the login screen | Server is always `localhost:5050` |

Other changes in this step:
- **Removed:** audit log (table + screen), admin "View students of a course", separate "Assign instructor" button (the instructor is now chosen in the course form).
- **Database:** `audit_log` table removed; `users.email` is now `NOT NULL` (required). Database recreated.
- `db.properties`: `server.port` line removed (port is a constant in `Server.java` and `ClientConnection.java`).
- `run.ps1`, `.vscode/launch.json`, `TEAM_PLAN.md` updated to the new class names.
- **Backup:** the whole first version is saved in `old_version_backup.zip`.
- Tested again: 59 / 59 operations passed, last-seat test passed.

### Step 9 — CSV export added back
- Admin → **Reports** tab → **Export to CSV** button. Saves `registration_report.csv` (course, instructor, registered, capacity, average grade). Method `exportCsv()` in `AdminController.java`.

### Step 10 — Login title changed (by you)
- The login screen title in `LoginController.java` was changed to "inb elhaithem project .. ".

---

## 3. Every file and the spec requirement it covers

### Project root

| File | What it contains | Spec |
|---|---|---|
| `README.md` | This file | — |
| `TEAM_PLAN.md` | Work split on 4 members + timeline (Arabic) | §11 Team organization |
| `db.properties` | MySQL URL, user, password. Read **only by the server** | §3 (client never touches the DB) |
| `run.ps1` | Compiles everything into `bin/`, then runs `server`, `client` or `test` | — |
| `.vscode/settings.json` | Tells VS Code where the sources and the `.jar` libraries are (JavaFX + MySQL driver) | — |
| `.vscode/launch.json` | The 3 run buttons in Run and Debug; the client one adds the JavaFX `--module-path` | — |
| `lib/mysql-connector-j-26.10.0.jar` | MySQL JDBC driver (only the server uses it) | §6 JDBC |
| `old_version_backup.zip` | Backup of the first (layered) version | — |
| `docs/Project_Explanation.pdf/.html` | Long explanation of the **first** version (see Step 7) | — |

### `database/schema.sql` — Spec §6 Database

| Part | What it does | Spec requirement |
|---|---|---|
| `DROP DATABASE ... CREATE DATABASE university_db` | Recreates the database (safe to run again) | — |
| `users` | user_id, username, password_hash, full_name, email, role | Users table |
| `students` | student_id, user_id → users, department, academic_year | Students table |
| `instructors` | instructor_id, user_id → users, department | Instructors table |
| `courses` | course_id, course_name, description, department, schedule, capacity, instructor_id → instructors | Courses table |
| `enrollments` | enrollment_id, student_id, course_id, enrollment_date, status (ENROLLED/DROPPED) | Enrollments table |
| `grades` | grade_id, enrollment_id → enrollments, grade, remarks | Grades table |
| `PRIMARY KEY`, `FOREIGN KEY` on every table | Links between tables | "Define primary keys and foreign keys" |
| `ENUM`, `CHECK (capacity > 0)`, `CHECK (grade BETWEEN 0 AND 100)`, `CHECK (academic_year BETWEEN 1 AND 5)`, `UNIQUE`, `NOT NULL`, `DECIMAL(5,2)` | Correct types and limits | "Use suitable data types and constraints" |
| `UNIQUE (student_id, course_id)` | The DB itself refuses registering twice | "Prevent duplicate registration" |
| `ON DELETE CASCADE` / `ON DELETE SET NULL` | Deleting a user removes their registrations; deleting an instructor leaves the course unassigned | Data integrity |
| `password_hash CHAR(64)` + `SHA2('1234',256)` in sample data | Passwords stored hashed, never plain | Bonus: improved authentication |
| `INSERT INTO ...` | 1 admin, 2 instructors, 3 students, 4 courses, 5 registrations, 2 grades | — |

### `src/model/` — shared by client and server

Like Laravel models: they describe the data. Each has a constructor, getters, `toLine()` (object → one text line to send on the socket) and `fromLine()` (line → object).

| File | What it contains | Spec |
|---|---|---|
| `User.java` | userId, username, fullName, email, role. Base class | §4 roles; OOP (inheritance) |
| `Student.java` | `extends User` + studentId, department, academicYear | Students table, student profile |
| `Instructor.java` | `extends User` + instructorId, department. `toString()` = name (for the ComboBox) | Instructors table |
| `Course.java` | All course fields + `enrolled` and `getSeatsLeft()` | §5 "available seats" |
| `Enrollment.java` | A student in a course + grade + remarks. `getLetter()` gives A/B/C/D/F or "Pending" | Registered courses, grades, class lists |

The getters are what `PropertyValueFactory` uses to fill the table columns (e.g. `"seatsLeft"` → `getSeatsLeft()`).

### `src/server/` — the application server (Spec §3, §6, §7, §8)

#### `Server.java`
| Code | What it does | Spec requirement |
|---|---|---|
| `PORT = 5050` | Server port | — |
| Database check at start | Prints "Database connection OK" or stops with a clear message | — |
| `new ServerSocket(PORT)` + `accept()` loop | Waits for clients | §7 "Use ServerSocket on the server" |
| `Executors.newFixedThreadPool(50)` + `pool.execute(new ClientHandler(socket))` | Each client gets its own thread from the pool | §8 "Handle each client in a separate thread or use an ExecutorService" / "serve multiple clients simultaneously" |
| `onlineUsers` = `Collections.synchronizedList(...)` | Names of logged-in users; synchronized because many threads change it | §8 "Protect shared resources" + Bonus "display connected users" |

#### `ClientHandler.java` — one per client, the server's "controller"
| Part | What it does | Spec requirement |
|---|---|---|
| `run()` | Loop: `in.readUTF()` → `handleRequest()` → `out.writeUTF(reply)` | §7 DataInputStream / DataOutputStream |
| `catch (IOException)` + `finally logout()` | Client closed the window or lost connection → removed cleanly | §7 "Handle unexpected client disconnections" |
| `handleRequest()` | Splits `COMMAND;values`, requires login first, then sends the command to `studentCommand` / `instructorCommand` / `adminCommand` by the user's role | §5 role-based access, §7 message format |
| `catch (ArrayIndexOutOfBounds / NumberFormat)` → `ERROR;Invalid request` | Bad or missing values | §7 "Handle invalid requests" |
| `catch (SQLException)` → `ERROR;Database error` | Server never crashes on DB errors | Exception handling |
| Fields `userId, role, studentId, instructorId` | Who is logged in **on this connection**. The server uses these ids, never ids sent by the client | Security |
| `login()` / `logout()` | Checks username + hashed password with JDBC; adds/removes from `onlineUsers` | §4 log in / log out, §9 step 3 |
| `getCourses(search)` | Course list with `LIKE ?` search on name, department, instructor | §4 browse courses, §5 search/filtering |
| **`registerCourse()`** | `static synchronized` + transaction + `SELECT ... FOR UPDATE` → checks duplicate, checks seats, inserts, commits (or rolls back) | §6 duplicate + capacity + transactions, **§8 "two students cannot both register for the final seat"**, §9 |
| `dropCourse()` | Drops a course (refused if it already has a grade) | §4 drop a course |
| `myCourses()` | Registered courses + grades of the student (`MY_COURSES` and `VIEW_GRADES`) | §4 view registered courses, grades, results |
| `getProfile()`, `updateEmail()`, `changePassword()` | Student profile; only e-mail and password can change | §4 "update permitted profile information" |
| `teachingCourses()` | Instructor's assigned courses | §4 instructor: view assigned courses |
| `classList()` | Students of one course (only if the instructor teaches it) | §4 view enrolled students / class lists |
| `updateGrade()` | Grade 0–100; only for students in his/her courses; `INSERT ... ON DUPLICATE KEY UPDATE` | §4 enter or update grades |
| `getStudents()`, `getInstructors()` | Lists for the admin | §4 admin |
| `addUser()` | Inserts into `users` **and** `students`/`instructors` in **one transaction** | §4 create accounts, §6 transactions |
| `updateUser()` | Edits name, e-mail, department, year; new password only if typed (transaction) | §4 edit accounts |
| `deleteUser()` | Deletes a user (admin can't delete himself/herself) | §4 delete accounts |
| `saveCourse()` | Add (id 0) or update a course; capacity > 0 and not below current registrations; instructor chosen here (`0` = none) | §4 create/update courses, assign instructors, set capacity |
| `deleteCourse()` | Removes a course | §4 remove courses |
| `report()` | Per course: name, instructor, registered, capacity, average grade | §4 registration summaries and reports |
| `onlineUsers()` | Reads `Server.onlineUsers` inside `synchronized` | Bonus connected users |
| `queryInt()` | Small helper: run a query that returns one number | — |
| Every query | Uses `PreparedStatement` with `?` | §6 "Use PreparedStatement to reduce SQL injection" |

#### `DatabaseConnection.java`
| Code | What it does | Spec |
|---|---|---|
| `static { ... }` | Reads `db.properties` once | — |
| `getConnection()` | New JDBC connection each time → each thread has its own | §6 JDBC on the server side, §8 thread safety |
| `hash(text)` | SHA-256 (same result as MySQL `SHA2(...,256)`) | Bonus improved authentication |

### `src/client/` — the JavaFX application (Spec §3, §5, §8)

No file here imports `java.sql` — the client **never** talks to the database (spec §3).

#### `ClientConnection.java`
| Code | What it does | Spec requirement |
|---|---|---|
| `new Socket("localhost", 5050)` | Connects to the server | §7 "Use Socket on the client" |
| `send(request)` — `synchronized` | `writeUTF(request)` then `readUTF()`. synchronized so two requests never mix on the socket. On error returns `ERROR;Cannot reach the server` and reconnects next time | §7 connection errors, §8 protect shared resources |
| **`sendInBackground(request, whenDone)`** | Sends on a new `Thread`, then `Platform.runLater(...)` to update the screen on the JavaFX thread | **§8 "Do not block the JavaFX application thread"** |
| `makeRequest("CMD", values...)` | Builds `CMD;v1;v2` and removes `;` / new lines typed by the user | §7 message format |
| `isOk()`, `getMessage()`, `getLines()` | Read the server's reply | §7 success / failure responses |

#### `UIHelper.java`
| Code | What it does | Spec |
|---|---|---|
| `addColumn(table, title, property)` | Adds a `TableColumn` with `PropertyValueFactory` | §5 TableView |
| `showReply()`, `showError()`, `showMessage()` | Info / error `Alert`s | §5 "confirmation and error messages", Alert |
| `confirm()` | Yes/No `Alert` before register, drop, delete, logout | §5 confirmation |
| `topBar()` | "Welcome, name (role)" + Logout button on every dashboard | §4 log out |

#### `LoginController.java` — the app starts here
| Code | What it does | Spec requirement |
|---|---|---|
| `extends Application`, `main()`, `start(Stage)` | JavaFX entry point | §5 Stage, Scene |
| `showLogin()` | `TextField`, `PasswordField`, `Button` (Enter works), red error `Label` | §5 Login screen |
| Empty-field check | Refuses empty username/password before sending | §5 "input validation" |
| `switch (user.getRole())` | Opens `StudentController`, `InstructorController` or `AdminController` | §5 "role-based access", "Dashboard customized for each user role" |

#### `StudentController.java` — student dashboard (4 tabs)
| Tab / method | What it does | Spec requirement |
|---|---|---|
| **Courses** tab — `searchField` + `loadCourses()` | Table: course, department, instructor, schedule, capacity, seats left. **Search box at the top filters while typing** | §5 "Course list with search or filtering", §4 browse courses |
| `showDetails()` | Alert with instructor, schedule, available seats, description | §5 "Course details showing instructor, schedule, and available seats" |
| `register()` | Confirm → `REGISTER_COURSE` → success or error message → tables refresh | §5 "Course registration screen with confirmation and error messages", §9 |
| **My Courses** tab — `drop()` | Registered courses + Drop button | §4 view registered courses, drop a course |
| **Grades** tab — `loadGrades()` | Course, grade, letter, remarks + average | §5 "academic results screen" |
| **Profile** tab | Username, name, department, year (read-only); edit e-mail; change password | §5 "Student profile", §4 update permitted info |

#### `InstructorController.java` — instructor dashboard
| Part | What it does | Spec requirement |
|---|---|---|
| `coursesBox` (`ComboBox<Course>`) | The instructor's assigned courses | §4 view assigned courses, §5 ComboBox |
| `studentsTable` + `infoLabel` | Students of the chosen course + "x students of y seats" | §4 view enrolled students, class lists, enrollment info |
| `gradeField`, `remarksField`, `saveGrade()` | Click a student → type grade (checked 0–100) → Save | §5 "Instructor grade-entry screen" |

#### `AdminController.java` — admin dashboard (4 tabs)
| Tab / method | What it does | Spec requirement |
|---|---|---|
| **Students** tab | Table + form (username, password, name, e-mail, department, year) + Add / Update / Delete / Clear. Click a row to fill the form | §4 create, edit, delete student accounts, §5 admin screens |
| **Instructors** tab | Same for instructors | §4 create, edit, delete instructor accounts |
| **Courses** tab | Table + form (name, department, description, schedule, capacity, instructor `ComboBox`) | §4 create/update/remove courses, assign instructors, set capacity |
| **Reports** tab — `loadReport()` | Registration summary per course + users online now | §4 registration summaries and reports, Bonus connected users |
| `exportCsv()` | **Export to CSV** button → `FileChooser` → `registration_report.csv` | Bonus exportable reports |
| `afterSave()` | Shows the result and reloads the tables | — |

### `src/test/LastSeatTest.java` — proof for Spec §8
Creates a course with **1 seat** and 10 students, starts **10 threads** that each log in and press Register at the same moment, counts the successes (with `synchronized`), prints PASS if **exactly one** got the seat, then deletes the test data.
Last result: `PASS: only 1 student got the last seat`.

---

## 4. The protocol — all commands

The client sends one line with `writeUTF`; the server replies with one `writeUTF`.
Reply = `OK;message` or `ERROR;message`, and for lists one extra line per object (from `toLine()`).

| Who | Command | Values sent |
|---|---|---|
| Everyone | `LOGIN` | username; password |
| Everyone | `LOGOUT` | — |
| Everyone | `GET_COURSES` | search text (can be empty) |
| Student | `REGISTER_COURSE` | courseId |
| Student | `DROP_COURSE` | courseId |
| Student | `MY_COURSES` / `VIEW_GRADES` | — |
| Student | `GET_PROFILE` | — |
| Student | `UPDATE_PROFILE` | email |
| Student | `CHANGE_PASSWORD` | old; new |
| Instructor | `MY_TEACHING_COURSES` | — |
| Instructor | `CLASS_LIST` | courseId |
| Instructor | `UPDATE_GRADE` | enrollmentId; grade; remarks |
| Admin | `GET_STUDENTS` / `GET_INSTRUCTORS` | — |
| Admin | `ADD_STUDENT` | username; password; name; email; department; year |
| Admin | `ADD_INSTRUCTOR` | username; password; name; email; department |
| Admin | `UPDATE_STUDENT` | userId; name; email; department; year; newPassword (empty = keep) |
| Admin | `UPDATE_INSTRUCTOR` | userId; name; email; department; newPassword |
| Admin | `DELETE_USER` | userId |
| Admin | `ADD_COURSE` | name; description; department; schedule; capacity; instructorId (0 = none) |
| Admin | `UPDATE_COURSE` | courseId + same as ADD_COURSE |
| Admin | `DELETE_COURSE` | courseId |
| Admin | `REPORT` | — |
| Admin | `ONLINE_USERS` | — |

The spec's example operations (LOGIN, GET_COURSES, REGISTER_COURSE, DROP_COURSE, VIEW_GRADES, ADD_COURSE, UPDATE_GRADE) all exist.
A command of another role returns `ERROR;You are not allowed to do this`.

**Example — a student registers (spec §9):**
```
client → REGISTER_COURSE;2
server   checks login + role → registerCourse(): lock, transaction, duplicate?, seats?, INSERT, COMMIT
server → OK;Registered successfully        (or  ERROR;Sorry, this course is full)
client   shows the Alert and reloads the tables
```

---

## 5. Spec checklist

| § | Requirement | Done | Where |
|---|---|---|---|
| 3 | Client ↔ server only through sockets; client never uses the DB | ✔ | `ClientConnection`, `Server` |
| 4 | Student: login/logout, profile, browse, register/drop, courses/grades | ✔ | `StudentController` + `ClientHandler` |
| 4 | Instructor: courses, students, class lists, grades | ✔ | `InstructorController` |
| 4 | Admin: accounts, courses, assign instructor, capacity, reports | ✔ | `AdminController` |
| 5 | Login with validation and role-based access | ✔ | `LoginController` |
| 5 | Dashboard per role | ✔ | 3 controllers |
| 5 | Course list with search/filtering | ✔ | Student → Courses tab |
| 5 | Course details (instructor, schedule, seats) | ✔ | `StudentController.showDetails()` |
| 5 | Registration with confirmation and errors | ✔ | `StudentController.register()` |
| 5 | Profile and academic results | ✔ | Student → Profile, Grades |
| 5 | Instructor grade entry | ✔ | `InstructorController` |
| 5 | Admin user and course screens | ✔ | `AdminController` |
| 6 | 6 tables, PK/FK, types, constraints | ✔ | `schema.sql` |
| 6 | No duplicate registration, capacity check | ✔ | `UNIQUE` + `registerCourse()` |
| 6 | PreparedStatement | ✔ | every query in `ClientHandler` |
| 6 | Transactions | ✔ | `registerCourse`, `addUser`, `updateUser` |
| 7 | ServerSocket / Socket, DataInput/OutputStream | ✔ | `Server`, `ClientHandler`, `ClientConnection` |
| 7 | Message format, OK/ERROR replies | ✔ | section 4 above |
| 7 | Connection errors, invalid requests, disconnections | ✔ | `ClientHandler.run/handleRequest`, `ClientConnection.send` |
| 8 | Many clients at once (thread pool) | ✔ | `Server` |
| 8 | JavaFX thread never blocked | ✔ | `sendInBackground` |
| 8 | Shared resources protected, last seat safe | ✔ | `synchronized`, `FOR UPDATE`, `LastSeatTest` |
| 9 | Registration use case end to end | ✔ | section 4 example |
| 10 | Bonus: search, connected users, CSV export, password change/hashing | ✔ | see files above |
| 10 | Bonus: chat, notifications | ✘ | not done |
| 11 | Team organization | ✔ | `TEAM_PLAN.md` |
