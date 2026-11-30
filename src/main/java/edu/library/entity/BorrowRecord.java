package edu.library.entity;

import edu.library.model.Book;
import edu.library.model.User;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** One loan of one book by one member (table borrow_records). */
@Entity
@Table(name = "borrow_records")
public class BorrowRecord {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "borrow_date", nullable = false)
    private LocalDate borrowDate;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "return_date")
    private LocalDate returnDate;

    @Column(name = "renew_count", nullable = false)
    private int renewCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoanStatus status = LoanStatus.ACTIVE;

    public BorrowRecord() { }

    public BorrowRecord(User user, Book book, LocalDate borrowDate, LocalDate dueDate) {
        this.user = user;
        this.book = book;
        this.borrowDate = borrowDate;
        this.dueDate = dueDate;
        this.status = LoanStatus.ACTIVE;
    }

    /** Still with the member and the due date has passed. */
    public boolean isOverdue(LocalDate today) {
        return status.isOpen() && today.isAfter(dueDate);
    }

    /** Days after the due date on the given day (0 if not late). */
    public long daysLate(LocalDate day) {
        return Math.max(0, ChronoUnit.DAYS.between(dueDate, day));
    }

    /** Days late today for open loans, or at return time for closed ones (used by the JSPs). */
    public long getDaysLate() {
        return daysLate(returnDate != null ? returnDate : LocalDate.now());
    }

    public boolean isOpen() { return status.isOpen(); }

    public String getBorrowDateText() { return format(borrowDate); }
    public String getDueDateText() { return format(dueDate); }
    public String getReturnDateText() { return format(returnDate); }

    private static String format(LocalDate d) { return d == null ? "" : d.format(DISPLAY); }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Book getBook() { return book; }
    public LocalDate getBorrowDate() { return borrowDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }
    public int getRenewCount() { return renewCount; }
    public void setRenewCount(int renewCount) { this.renewCount = renewCount; }
    public LoanStatus getStatus() { return status; }
    public void setStatus(LoanStatus status) { this.status = status; }
}
