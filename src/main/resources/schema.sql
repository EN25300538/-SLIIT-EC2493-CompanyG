-- =============================================================================
-- Company G - Anonymous Student Feedback System
-- SQLite Database Schema (SLIIT Faculty of Engineering)
--
-- SECTION 8 ANONYMITY DESIGN ENFORCEMENT:
-- - access_codes and responses share NO foreign key, NO shared ID, and NO
--   timestamp that could link an access code to a submitted response.
-- - responses uses a non-sequential UUID (TEXT PRIMARY KEY) and stores at most
--   a date-only string (YYYY-MM-DD) with zero student/IP/device identifiers.
-- =============================================================================

PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS modules (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    level INTEGER NOT NULL CHECK (level BETWEEN 1 AND 4),
    department TEXT NOT NULL,
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS lecturers (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    staff_id TEXT NOT NULL UNIQUE,
    full_name TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    department TEXT NOT NULL,
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS semesters (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    start_date TEXT NOT NULL,
    end_date TEXT NOT NULL,
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS feedback_sessions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    module_id INTEGER NOT NULL,
    lecturer_id INTEGER NOT NULL,
    semester_id INTEGER NOT NULL,
    title TEXT NOT NULL,
    open_date TEXT NOT NULL,
    close_date TEXT NOT NULL,
    enrolment_count INTEGER NOT NULL CHECK (enrolment_count > 0),
    status TEXT NOT NULL CHECK (status IN ('SCHEDULED', 'OPEN', 'CLOSED')),
    qr_token TEXT NOT NULL UNIQUE,
    FOREIGN KEY (module_id) REFERENCES modules(id) ON DELETE RESTRICT,
    FOREIGN KEY (lecturer_id) REFERENCES lecturers(id) ON DELETE RESTRICT,
    FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS questions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    section_name TEXT NOT NULL,
    question_text TEXT NOT NULL,
    question_type TEXT NOT NULL CHECK (question_type IN ('RATING', 'MULTIPLE_CHOICE', 'TEXT')),
    mandatory INTEGER NOT NULL DEFAULT 1 CHECK (mandatory IN (0, 1)),
    display_order INTEGER NOT NULL,
    options TEXT,
    min_rating INTEGER DEFAULT 1,
    max_rating INTEGER DEFAULT 5,
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS session_questions (
    session_id INTEGER NOT NULL,
    question_id INTEGER NOT NULL,
    display_order INTEGER NOT NULL,
    PRIMARY KEY (session_id, question_id),
    FOREIGN KEY (session_id) REFERENCES feedback_sessions(id) ON DELETE CASCADE,
    FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE RESTRICT
);

-- Single-use access codes table.
-- Deliberately contains NO timestamp and NO reference to responses.
CREATE TABLE IF NOT EXISTS access_codes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    session_id INTEGER NOT NULL,
    code TEXT NOT NULL UNIQUE,
    used INTEGER NOT NULL DEFAULT 0 CHECK (used IN (0, 1)),
    FOREIGN KEY (session_id) REFERENCES feedback_sessions(id) ON DELETE CASCADE
);

-- Anonymous responses table.
-- Uses random UUID primary key (no insertion-order correlation with access_codes),
-- stores NO access_code, NO user/student ID, NO IP address, and NO precise timestamp.
CREATE TABLE IF NOT EXISTS responses (
    id TEXT PRIMARY KEY,
    session_id INTEGER NOT NULL,
    submission_date TEXT,
    FOREIGN KEY (session_id) REFERENCES feedback_sessions(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS response_answers (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    response_id TEXT NOT NULL,
    question_id INTEGER NOT NULL,
    rating_value INTEGER,
    selected_option TEXT,
    text_value TEXT,
    FOREIGN KEY (response_id) REFERENCES responses(id) ON DELETE CASCADE,
    FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE RESTRICT
);

-- Staff users (Administrator, Dean, Lecturer in Charge) - Students never log in.
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    salt TEXT NOT NULL,
    full_name TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    role TEXT NOT NULL CHECK (role IN ('ADMIN', 'DEAN', 'LIC')),
    lecturer_id INTEGER,
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
    FOREIGN KEY (lecturer_id) REFERENCES lecturers(id) ON DELETE SET NULL
);

-- Generated feedback reports and approval/delivery workflow state.
CREATE TABLE IF NOT EXISTS reports (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    session_id INTEGER NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED')),
    file_path TEXT,
    file_name TEXT,
    reviewed_by INTEGER,
    review_comment TEXT,
    reviewed_at TEXT,
    delivery_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'RETRYING')),
    delivery_attempts INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL,
    FOREIGN KEY (session_id) REFERENCES feedback_sessions(id) ON DELETE RESTRICT,
    FOREIGN KEY (reviewed_by) REFERENCES users(id) ON DELETE SET NULL
);

-- Audit log for report status and administrative actions (never contains student data).
CREATE TABLE IF NOT EXISTS audit_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    report_id INTEGER,
    actor_username TEXT NOT NULL,
    actor_role TEXT NOT NULL,
    action TEXT NOT NULL,
    details TEXT,
    occurred_at TEXT NOT NULL,
    FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_access_codes_session ON access_codes(session_id, used);
CREATE INDEX IF NOT EXISTS idx_responses_session ON responses(session_id);
CREATE INDEX IF NOT EXISTS idx_response_answers_response ON response_answers(response_id);
CREATE INDEX IF NOT EXISTS idx_response_answers_question ON response_answers(question_id);
CREATE INDEX IF NOT EXISTS idx_reports_session_status ON reports(session_id, status);
