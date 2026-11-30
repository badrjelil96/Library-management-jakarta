CREATE DATABASE IF NOT EXISTS library_db CHARACTER SET utf8mb4;
USE library_db;

CREATE TABLE IF NOT EXISTS books (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    title            VARCHAR(200) NOT NULL,
    author           VARCHAR(150) NOT NULL,
    isbn             VARCHAR(20)  NOT NULL UNIQUE,
    category         VARCHAR(80)  NOT NULL,
    total_copies     INT NOT NULL CHECK (total_copies >= 0),
    available_copies INT NOT NULL CHECK (available_copies >= 0),
    CONSTRAINT chk_available CHECK (available_copies <= total_copies)
);

INSERT INTO books (title, author, isbn, category, total_copies, available_copies) VALUES
('Clean Code', 'Robert C. Martin', '9780132350884', 'Programming', 3, 3),
('Introduction to Algorithms', 'Thomas H. Cormen', '9780262046305', 'Algorithms', 2, 2),
('Digital Design', 'M. Morris Mano', '9780132774208', 'Electronics', 4, 4);
