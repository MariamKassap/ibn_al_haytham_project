# Smart University Management System (Java OOP 3 project)

> **This is the `first-version` branch** (the first, layered version: `common/`, `server/db/` DAOs, views).
> The simplified version is on `main`. This branch uses its own `database/schema.sql` (with the `audit_log` table) — run it before starting the server.
> Copy `db.properties.example` to `db.properties` and put your MySQL password.


JavaFX client  ⇄ (TCP sockets) ⇄  Java server (thread pool)  ⇄ (JDBC)  ⇄  MySQL

## Folder map
| Path | What it is | Team member |
|---|---|---|
| `database/schema.sql` | Tables, keys, constraints, sample data | Member 2 (DB) |
| `src/common/` | `Protocol` (command names), `Request`, `Response` — shared by client & server | Member 3 (Network) |
| `src/server/db/` | JDBC: `DBConnection`, `UserDAO`, `CourseDAO`, `EnrollmentDAO`, `AuditDAO` | Member 2 (DB) |
| `src/server/` | `ServerMain` (ServerSocket + thread pool), `ClientHandler` (one per client) | Member 3 (Network) |
| `src/client/` | JavaFX screens + `ServerConnection` + `Async` (background network calls) | Member 1 (GUI) |
| `src/test/LastSeatTest.java` | 10 clients race for 1 seat — only 1 must win | Member 4 (Testing) |
| `TEAM_PLAN.md` | How the work is split on 4 people | everyone |

## One-time setup
1. **MySQL JDBC driver**: put `mysql-connector-j-9.x.x.jar` in the `lib/` folder.
2. **Database**: open `database/schema.sql` in MySQL Workbench and run it (⚡).
3. **Password**: write your MySQL root password in `db.properties`.

## Run (VS Code)
Run and Debug panel (Ctrl+Shift+D) →
1. **1) Run Server** — wait for `Server listening on port 5050`
2. **2) Run Client (JavaFX)** — run it 2–3 times to see several users at once
3. **3) Last-seat concurrency test** (optional, server must be running)

Or from a terminal: `./run.ps1 server`, `./run.ps1 client`, `./run.ps1 test`

## Sample accounts (password `1234`)
| Username | Role |
|---|---|
| `admin` | Admin |
| `dr.sara`, `dr.omar` | Instructors |
| `ahmed`, `mona`, `youssef` | Students |

"Computer Networks" has capacity 2 and is already full-ish — good for testing "course is full".

## Protocol
Every request: `writeUTF(command)`, `writeInt(argCount)`, `writeUTF(arg)`...
Every response: `writeUTF("OK"|"ERROR")`, `writeUTF(message)`, `writeInt(rowCount)`, then each row as `writeInt(cols)` + `writeUTF(value)`...
All command names and their arguments are listed in `src/common/Protocol.java`.

## Where each requirement is
| Requirement | Where |
|---|---|
| Client never touches DB | `client/` has no `java.sql` import at all |
| PreparedStatement | `DBConnection.query/update` — every SQL uses `?` |
| Transactions | `EnrollmentDAO.register`, `UserDAO.addUser/updateUser` |
| No duplicate registration | `UNIQUE(student_id, course_id)` + check in `register` |
| Capacity check / last seat | `EnrollmentDAO.register`: `synchronized` + `SELECT ... FOR UPDATE` |
| Multiple clients | `ServerMain`: `ExecutorService` + one `ClientHandler` per socket |
| UI never freezes | `client/Async.java`: `Task` on a background thread |
| Role-based access | Client: `ClientMain.showDashboard`; Server: `ClientHandler.requireRole` |
| Disconnects / errors | `ClientHandler.run` catches EOF; `ServerConnection` reconnects; all errors → `Alert` |
| Bonus | connected users, audit log, CSV export, password change, live search |
