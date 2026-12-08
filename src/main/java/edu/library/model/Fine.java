package edu.library.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Fine for one late loan (table fines, Module 4). Amount = days late x 10 RMB (FR-21). */
@Entity
@Table(name = "fines")
public class Fine {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "borrow_record_id", nullable = false, unique = true)
    private BorrowRecord loan;

    @Column(name = "days_late", nullable = false)
    private int daysLate;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private boolean paid;

    @Column(name = "created_at", nullable = false)
    private LocalDate createdAt;

    @Column(name = "paid_at")
    private LocalDate paidAt;

    public Fine() { }

    public Fine(User user, BorrowRecord loan, int daysLate, BigDecimal amount, LocalDate createdAt) {
        this.user = user;
        this.loan = loan;
        this.daysLate = daysLate;
        this.amount = amount;
        this.createdAt = createdAt;
    }

    public String getCreatedAtText() { return createdAt == null ? "" : createdAt.format(DISPLAY); }
    public String getPaidAtText() { return paidAt == null ? "" : paidAt.format(DISPLAY); }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public BorrowRecord getLoan() { return loan; }
    public int getDaysLate() { return daysLate; }
    public BigDecimal getAmount() { return amount; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public LocalDate getCreatedAt() { return createdAt; }
    public LocalDate getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDate paidAt) { this.paidAt = paidAt; }
}
