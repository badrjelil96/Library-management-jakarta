package edu.library.dao;

import edu.library.model.Reservation;
import edu.library.model.ReservationStatus;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.util.List;

/** Queries for the reservations table (Module 4). Methods with an EntityManager run inside the caller's transaction. */
public class ReservationDao {

    private static final List<ReservationStatus> OPEN = List.of(ReservationStatus.WAITING, ReservationStatus.READY);

    /** Reservations of one member, open ones first. */
    public List<Reservation> findByUser(Integer userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<Reservation> list = new java.util.ArrayList<>(em.createQuery(
                            "SELECT r FROM Reservation r WHERE r.user.id = :u ORDER BY r.createdAt DESC", Reservation.class)
                    .setParameter("u", userId).setMaxResults(100).getResultList());
            list.sort(java.util.Comparator.comparing(r -> r.getStatus().isOpen() ? 0 : 1));
            return list;
        }
    }

    /** READY reservations of a member (books kept for him: notification, FR-24). */
    public List<Reservation> findReadyByUser(Integer userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT r FROM Reservation r WHERE r.user.id = :u AND r.status = :s "
                            + "ORDER BY r.expiresAt", Reservation.class)
                    .setParameter("u", userId).setParameter("s", ReservationStatus.READY).getResultList();
        }
    }

    /** All open reservations (librarian view), oldest first. */
    public List<Reservation> findOpen() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT r FROM Reservation r WHERE r.status IN :open "
                            + "ORDER BY r.book.title, r.createdAt", Reservation.class)
                    .setParameter("open", OPEN).getResultList();
        }
    }

    /** Position in the waiting queue of the book (1 = next). */
    public long queuePosition(Reservation r) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT COUNT(x) FROM Reservation x WHERE x.book.id = :b AND x.status = :w "
                            + "AND (x.createdAt < :c OR (x.createdAt = :c AND x.id <= :id))", Long.class)
                    .setParameter("b", r.getBook().getId()).setParameter("w", ReservationStatus.WAITING)
                    .setParameter("c", r.getCreatedAt()).setParameter("id", r.getId())
                    .getSingleResult();
        }
    }

    public Reservation findOpenByUserAndBook(EntityManager em, Integer userId, Long bookId) {
        List<Reservation> list = em.createQuery("SELECT r FROM Reservation r WHERE r.user.id = :u "
                        + "AND r.book.id = :b AND r.status IN :open", Reservation.class)
                .setParameter("u", userId).setParameter("b", bookId).setParameter("open", OPEN)
                .getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    public List<Reservation> findReadyForBook(EntityManager em, Long bookId) {
        return em.createQuery("SELECT r FROM Reservation r WHERE r.book.id = :b AND r.status = :s", Reservation.class)
                .setParameter("b", bookId).setParameter("s", ReservationStatus.READY).getResultList();
    }

    /** Oldest WAITING reservation of the book (first come, first served – RS-02), or null. */
    public Reservation findNextWaiting(EntityManager em, Long bookId) {
        List<Reservation> list = em.createQuery("SELECT r FROM Reservation r WHERE r.book.id = :b AND r.status = :s "
                        + "ORDER BY r.createdAt, r.id", Reservation.class)
                .setParameter("b", bookId).setParameter("s", ReservationStatus.WAITING)
                .setMaxResults(1).getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    /** Ids of the books whose READY reservations ended before today. */
    public List<Long> findBooksWithExpired(EntityManager em, LocalDate today) {
        return em.createQuery("SELECT DISTINCT r.book.id FROM Reservation r WHERE r.status = :s AND r.expiresAt < :t", Long.class)
                .setParameter("s", ReservationStatus.READY).setParameter("t", today).getResultList();
    }

    public int expire(EntityManager em, LocalDate today) {
        return em.createQuery("UPDATE Reservation r SET r.status = :e WHERE r.status = :s AND r.expiresAt < :t")
                .setParameter("e", ReservationStatus.EXPIRED).setParameter("s", ReservationStatus.READY)
                .setParameter("t", today).executeUpdate();
    }
}
