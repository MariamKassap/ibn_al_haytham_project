-- =====================================================================
--  Smart University Management System - database schema (MySQL 8)
--  Run this whole file once (MySQL Workbench: File > Open SQL Script > ⚡)
--  It DROPS and recreates the database, so it is safe to re-run.
-- =====================================================================
DROP DATABASE IF EXISTS university_db;
CREATE DATABASE university_db CHARACTER SET utf8mb4;
USE university_db;

-- ---------- 1) users: login info for EVERYONE ----------
CREATE TABLE users (
    user_id       INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash CHAR(64)     NOT NULL,          -- SHA-256 as 64 hex chars
    full_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(100) UNIQUE,
    role          ENUM('STUDENT','INSTRUCTOR','ADMIN') NOT NULL
);

-- ---------- 2) students: extra info, one row per student user ----------
CREATE TABLE students (
    student_id    INT AUTO_INCREMENT PRIMARY KEY,
    user_id       INT NOT NULL UNIQUE,
    department    VARCHAR(50) NOT NULL,
    academic_year TINYINT NOT NULL CHECK (academic_year BETWEEN 1 AND 5),
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- ---------- 3) instructors ----------
CREATE TABLE instructors (
    instructor_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id       INT NOT NULL UNIQUE,
    department    VARCHAR(50) NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- ---------- 4) courses ----------
CREATE TABLE courses (
    course_id     INT AUTO_INCREMENT PRIMARY KEY,
    course_name   VARCHAR(100) NOT NULL,
    description   VARCHAR(500),
    department    VARCHAR(50)  NOT NULL,
    schedule      VARCHAR(100),                     -- e.g. "Sun/Tue 10:00-11:30"
    capacity      INT NOT NULL CHECK (capacity > 0),
    instructor_id INT NULL,                         -- a course can be unassigned
    FOREIGN KEY (instructor_id) REFERENCES instructors(instructor_id) ON DELETE SET NULL
);

-- ---------- 5) enrollments: which student is in which course ----------
CREATE TABLE enrollments (
    enrollment_id   INT AUTO_INCREMENT PRIMARY KEY,
    student_id      INT NOT NULL,
    course_id       INT NOT NULL,
    enrollment_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status          ENUM('ENROLLED','DROPPED') NOT NULL DEFAULT 'ENROLLED',
    UNIQUE (student_id, course_id),                 -- prevents duplicate registration
    FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE,
    FOREIGN KEY (course_id)  REFERENCES courses(course_id)   ON DELETE CASCADE
);

-- ---------- 6) grades: one grade per enrollment ----------
CREATE TABLE grades (
    grade_id      INT AUTO_INCREMENT PRIMARY KEY,
    enrollment_id INT NOT NULL UNIQUE,
    grade         DECIMAL(5,2) NOT NULL CHECK (grade BETWEEN 0 AND 100),
    remarks       VARCHAR(200),
    FOREIGN KEY (enrollment_id) REFERENCES enrollments(enrollment_id) ON DELETE CASCADE
);

-- ---------- 7) BONUS: audit log of admin actions ----------
CREATE TABLE audit_log (
    log_id     INT AUTO_INCREMENT PRIMARY KEY,
    user_id    INT,
    action     VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- =====================================================================
--  Sample data. Every password below is "1234".
--  SHA2('1234',256) gives the same hex string Java's SHA-256 produces.
-- =====================================================================
INSERT INTO users (username, password_hash, full_name, email, role) VALUES
 ('admin',    SHA2('1234',256), 'System Admin',     'admin@uni.edu',    'ADMIN'),
 ('dr.sara',  SHA2('1234',256), 'Dr. Sara Hassan',  'sara@uni.edu',     'INSTRUCTOR'),
 ('dr.omar',  SHA2('1234',256), 'Dr. Omar Khaled',  'omar@uni.edu',     'INSTRUCTOR'),
 ('ahmed',    SHA2('1234',256), 'Ahmed Ali',        'ahmed@uni.edu',    'STUDENT'),
 ('mona',     SHA2('1234',256), 'Mona Youssef',     'mona@uni.edu',     'STUDENT'),
 ('youssef',  SHA2('1234',256), 'Youssef Ibrahim',  'youssef@uni.edu',  'STUDENT');

INSERT INTO instructors (user_id, department) VALUES (2, 'Computer Science'), (3, 'Information Systems');

INSERT INTO students (user_id, department, academic_year) VALUES
 (4, 'Computer Science', 2), (5, 'Computer Science', 2), (6, 'Information Systems', 3);

INSERT INTO courses (course_name, description, department, schedule, capacity, instructor_id) VALUES
 ('Programming 3 (OOP)', 'JavaFX, JDBC, sockets and threads.',      'Computer Science',    'Sun/Tue 10:00-11:30', 30, 1),
 ('Data Structures',     'Lists, stacks, queues, trees and graphs.', 'Computer Science',    'Mon/Wed 12:00-13:30', 25, 1),
 ('Database Systems',    'Relational model, SQL and normalization.', 'Information Systems', 'Sun/Tue 14:00-15:30', 20, 2),
 ('Computer Networks',   'TCP/IP, routing and network programming.', 'Information Systems', 'Thu 09:00-12:00',     2,  2);  -- tiny capacity: good for testing "course full"

INSERT INTO enrollments (student_id, course_id) VALUES (1, 1), (1, 3), (2, 1), (3, 3), (3, 4);

INSERT INTO grades (enrollment_id, grade, remarks) VALUES (1, 88.5, 'Good work'), (3, 93, 'Excellent');
