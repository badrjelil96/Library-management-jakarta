-- Borrow & Return module (Member 3 – Aymane Aoulass)
-- Requires the tables `users` (Member 1) and `books` (Member 2).
-- Run after users and books.sql.

USE library_db;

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
