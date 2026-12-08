-- University Library Management System - full database script.
-- Creates every table of the application and a small set of demo books.
--
-- Run once:   mysql -u root -p < database/library_db.sql
-- Then open   http://localhost:8080/library/setup   to choose the admin password.
--
-- The application user (env vars DB_USER / DB_PASSWORD) needs SELECT, INSERT,
-- UPDATE and DELETE on library_db, for example:
--   CREATE USER 'library_user'@'localhost' IDENTIFIED BY '<choose a password>';
--   GRANT SELECT, INSERT, UPDATE, DELETE ON library_db.* TO 'library_user'@'localhost';

CREATE DATABASE IF NOT EXISTS library_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE library_db;

-- ---------------------------------------------------------------- users (Module 1)
CREATE TABLE IF NOT EXISTS users (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    email         VARCHAR(120) NULL,
    role          VARCHAR(20)  NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT chk_user_role   CHECK (role IN ('STUDENT', 'TEACHER', 'LIBRARIAN', 'ADMIN')),
    CONSTRAINT chk_user_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

-- ---------------------------------------------------------------- books (Module 2)
CREATE TABLE IF NOT EXISTS books (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    title            VARCHAR(200) NOT NULL,
    author           VARCHAR(150) NOT NULL,
    isbn             VARCHAR(20)  NOT NULL UNIQUE,
    category         VARCHAR(80)  NOT NULL,
    total_copies     INT NOT NULL CHECK (total_copies >= 0),
    available_copies INT NOT NULL CHECK (available_copies >= 0),
    CONSTRAINT chk_available CHECK (available_copies <= total_copies),
    INDEX idx_books_category (category)
);

-- ---------------------------------------------------------------- loans (Module 3)
CREATE TABLE IF NOT EXISTS borrow_records (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id      INT         NOT NULL,
    book_id      BIGINT      NOT NULL,
    borrow_date  DATE        NOT NULL,
    due_date     DATE        NOT NULL,
    return_date  DATE        NULL,
    renew_count  INT         NOT NULL DEFAULT 0,
    status       VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT fk_borrow_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_borrow_book FOREIGN KEY (book_id) REFERENCES books (id),
    CONSTRAINT chk_borrow_status CHECK (status IN ('ACTIVE', 'OVERDUE', 'RETURNED', 'RETURNED_LATE')),
    CONSTRAINT chk_borrow_dates CHECK (due_date >= borrow_date),
    INDEX idx_borrow_user_status (user_id, status),
    INDEX idx_borrow_book_status (book_id, status)
);

-- ---------------------------------------------------------------- fines (Module 4)
-- One fine per late loan: amount = days late x 10 RMB (FR-21).
CREATE TABLE IF NOT EXISTS fines (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          INT           NOT NULL,
    borrow_record_id BIGINT        NOT NULL UNIQUE,
    days_late        INT           NOT NULL,
    amount           DECIMAL(10,2) NOT NULL,
    paid             BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at       DATE          NOT NULL,
    paid_at          DATE          NULL,
    CONSTRAINT fk_fine_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_fine_loan FOREIGN KEY (borrow_record_id) REFERENCES borrow_records (id),
    CONSTRAINT chk_fine_amount CHECK (amount >= 0 AND days_late > 0),
    INDEX idx_fine_user_paid (user_id, paid)
);

-- ---------------------------------------------------------------- reservations (Module 4)
-- WAITING -> READY (book returned, member notified, 3 days to borrow) -> FULFILLED
--         -> CANCELLED (by the member) / EXPIRED (not borrowed in time)
CREATE TABLE IF NOT EXISTS reservations (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     INT         NOT NULL,
    book_id     BIGINT      NOT NULL,
    created_at  DATETIME    NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'WAITING',
    notified_at DATE        NULL,
    expires_at  DATE        NULL,
    CONSTRAINT fk_res_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_res_book FOREIGN KEY (book_id) REFERENCES books (id),
    CONSTRAINT chk_res_status CHECK (status IN ('WAITING', 'READY', 'FULFILLED', 'CANCELLED', 'EXPIRED')),
    INDEX idx_res_book_status (book_id, status),
    INDEX idx_res_user_status (user_id, status)
);

-- ---------------------------------------------------------------- first data
-- The admin password is chosen on first start at /setup (no password is stored here).
INSERT INTO users (username, password_hash, full_name, email, role, status)
SELECT 'admin', 'CHANGE_ME', 'Administrator', NULL, 'ADMIN', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'admin');

INSERT IGNORE INTO books (title, author, isbn, category, total_copies, available_copies) VALUES
('Clean Code', 'Robert C. Martin', '9780132350884', 'Programming', 3, 3),
('Introduction to Algorithms', 'Thomas H. Cormen', '9780262046305', 'Algorithms', 2, 2),
('Digital Design', 'M. Morris Mano', '9780132774208', 'Electronics', 4, 4),
('Computer Networking: A Top-Down Approach', 'James F. Kurose', '9780136681557', 'Networks', 3, 3),
('Operating System Concepts', 'Abraham Silberschatz', '9781119800361', 'Operating Systems', 3, 3),
('Computer Organization and Design', 'David A. Patterson', '9780128201091', 'Architecture', 2, 2),
('Effective Java', 'Joshua Bloch', '9780134685991', 'Programming', 2, 2),
('Database System Concepts', 'Abraham Silberschatz', '9780078022159', 'Databases', 2, 2);
