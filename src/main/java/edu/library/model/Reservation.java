package edu.library.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** A member waits for a book that has no available copy (table reservations, FR-23). */
@Entity
@Table(name = "reservations")
public class Reservation {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.WAITING;

    @Column(name = "notified_at")
    private LocalDate notifiedAt;

    @Column(name = "expires_at")
    private LocalDate expiresAt;

    public Reservation() { }

    public Reservation(User user, Book book, LocalDateTime createdAt) {
        this.user = user;
        this.book = book;
        this.createdAt = createdAt;
    }

    public String getCreatedAtText() { return createdAt == null ? "" : createdAt.toLocalDate().format(DAY); }
    public String getExpiresAtText() { return expiresAt == null ? "" : expiresAt.format(DAY); }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Book getBook() { return book; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public ReservationStatus getStatus() { return status; }
    public void setStatus(ReservationStatus status) { this.status = status; }
    public LocalDate getNotifiedAt() { return notifiedAt; }
    public void setNotifiedAt(LocalDate notifiedAt) { this.notifiedAt = notifiedAt; }
    public LocalDate getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDate expiresAt) { this.expiresAt = expiresAt; }
}
