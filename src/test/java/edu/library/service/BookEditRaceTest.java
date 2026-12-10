package edu.library.service;

import edu.library.dao.BookDao;
import edu.library.model.Book;
import edu.library.model.BorrowRecord;
import edu.library.model.User;
import edu.library.util.JPAUtil;
import edu.library.util.Tx;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Editing or deleting a book while a member borrows it (NFR-09).
 *
 * <p>Overlap tests: transaction A does what a borrow does (locks the book row, takes one copy,
 * writes the loan) and does not commit. The librarian's edit/delete runs in a worker thread.
 * The test waits until MySQL reports that exactly the worker's thread is blocked by A on the
 * {@code books} row, then commits A. The edit must keep A's borrowed copy; the delete must refuse.
 * Before the fix, the edit read the book without a lock and wrote back the old available count.
 *
 * <p>Same requirements as {@link BorrowPolicyRaceTest}: DB_USER / DB_PASSWORD, and SELECT on the
 * performance_schema lock tables for the overlap tests.
 */
@EnabledIfEnvironmentVariable(named = "DB_USER", matches = ".+")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class BookEditRaceTest {

    private boolean workerStillRunning;
    private User member;
    private Book book;
    private String isbn;

    @BeforeEach
    void createData() {
        String tag = "bk" + System.nanoTime();
        isbn = tag.substring(0, Math.min(20, tag.length()));
        Tx.run(em -> {
            member = new User(tag + "m", "x", "Book Race Member", tag + "m@test.local", "STUDENT");
            book = new Book("Edit Race Book", "Tester", isbn, "Test", 3);
            em.persist(member);
            em.persist(book);
            return new ArrayList<>();
        });
    }

    @AfterEach
    void deleteData() {
        if (workerStillRunning) {
            System.err.println("BookEditRaceTest: a worker did not stop; rows of user " + member.getId()
                    + " and book " + book.getId() + " were not deleted.");
            return;
        }
        Tx.run(em -> {
            em.createNativeQuery("DELETE FROM borrow_records WHERE user_id = :u").setParameter("u", member.getId()).executeUpdate();
            em.createNativeQuery("DELETE FROM users WHERE id = :u").setParameter("u", member.getId()).executeUpdate();
            em.createNativeQuery("DELETE FROM books WHERE id = :b").setParameter("b", book.getId()).executeUpdate();
            return new ArrayList<>();
        });
    }

    // ================================================================== overlap tests

    @Test
    void editDuringBorrowKeepsTheBorrowedCopy() throws Exception {
        List<String> result = overlap(this::borrowOneCopy,
                s -> s.updateBook(book.getId(), "Edited Title", "Tester", isbn, "Test", 3));
        assertEquals(List.of(), result);
        Book after = reload();
        assertEquals("Edited Title", after.getTitle());
        assertEquals(3, after.getTotalCopies());
        assertEquals(2, after.getAvailableCopies(), "the copy borrowed during the edit must stay borrowed");
    }

    @Test
    void editDuringBorrowRefusesTotalBelowBorrowed() throws Exception {
        // 0 copies is valid before the borrow, but not once the borrow has committed.
        List<String> result = overlap(this::borrowOneCopy,
                s -> s.updateBook(book.getId(), "Edit Race Book", "Tester", isbn, "Test", 0));
        assertEquals(List.of("Total copies cannot be less than the copies currently borrowed."), result);
        assertEquals(2, reload().getAvailableCopies());
        assertEquals(3, reload().getTotalCopies());
    }

    @Test
    void deleteDuringBorrowIsRefused() throws Exception {
        List<String> result = overlap(this::borrowOneCopy, s -> s.deleteBook(book.getId()));
        assertEquals(List.of("Cannot delete: 1 copy(ies) are currently borrowed."), result);
        assertNotNull(reload(), "the book must still exist");
    }

    // ================================================================== sequential tests

    @Test
    void tooLongTextIsRefusedWithAMessage() {
        List<String> errors = new BookService().updateBook(book.getId(), "x".repeat(BookService.MAX_TITLE + 1),
                "Tester", isbn, "Test", 3);
        assertEquals(List.of("Title is too long (max " + BookService.MAX_TITLE + " characters)."), errors);
        assertEquals("Edit Race Book", reload().getTitle());
    }

    @Test
    void deleteOfBookWithHistoryIsRefused() {
        Tx.run(em -> {
            BorrowRecord r = new BorrowRecord(em.find(User.class, member.getId()), em.find(Book.class, book.getId()),
                    LocalDate.now().minusDays(3), LocalDate.now().plusDays(11));
            r.setReturnDate(LocalDate.now());
            em.persist(r);
            return new ArrayList<>();
        });
        List<String> errors = new BookService().deleteBook(book.getId());
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).startsWith("Cannot delete: this book has loan or reservation history."), errors.get(0));
        assertNotNull(reload());
    }

    @Test
    void percentAndUnderscoreInSearchAreText() {
        BookDao dao = new BookDao();
        assertTrue(dao.search("Edit Race", null, null).stream().anyMatch(b -> b.getId().equals(book.getId())));
        assertTrue(dao.search("Edit%Book", null, null).stream().noneMatch(b -> b.getId().equals(book.getId())),
                "% must not work as a wildcard");
        assertTrue(dao.search("Edit_Race", null, null).stream().noneMatch(b -> b.getId().equals(book.getId())),
                "_ must not work as a wildcard");
    }

    // ================================================================== helpers

    /** What a borrow does in its transaction: lock the book, take one copy, write the loan. */
    private void borrowOneCopy(EntityManager a) {
        Book b = a.find(Book.class, book.getId(), LockModeType.PESSIMISTIC_WRITE);
        b.setAvailableCopies(b.getAvailableCopies() - 1);
        a.persist(new BorrowRecord(a.find(User.class, member.getId()), b, LocalDate.now(), LocalDate.now().plusDays(14)));
    }

    /** Same protocol as BorrowPolicyRaceTest.overlap, for BookService. */
    private List<String> overlap(Consumer<EntityManager> write,
                                 Function<BookService, List<String>> request) throws Exception {
        String problem = LockWaits.instrumentationProblem();
        assumeTrue(problem == null, () -> "Overlap tests skipped: " + problem);

        AtomicLong workerThread = new AtomicLong(-1);
        BookService service = new BookService();
        service.onTransactionStarted(em -> workerThread.set(LockWaits.currentThreadId(em)));

        ExecutorService pool = Executors.newSingleThreadExecutor();
        EntityManager a = JPAUtil.createEntityManager();
        EntityManager monitor = JPAUtil.createEntityManager();
        try {
            a.getTransaction().begin();
            long writerThread = LockWaits.currentThreadId(a);
            write.accept(a);
            a.flush();

            Future<List<String>> worker = pool.submit(() -> request.apply(service));
            assertEquals("books", LockWaits.await(monitor, writerThread, workerThread, worker),
                    "the worker waited on a lock of the wrong table");
            a.getTransaction().commit();                         // release: the worker continues now

            return worker.get(30, TimeUnit.SECONDS);
        } finally {
            try {
                if (a.getTransaction().isActive()) a.getTransaction().rollback();
            } finally {
                a.close();
                pool.shutdown();
                if (!pool.awaitTermination(70, TimeUnit.SECONDS)) {
                    workerStillRunning = true;
                    pool.shutdownNow();
                }
                monitor.close();
            }
        }
    }

    private Book reload() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.find(Book.class, book.getId());
        }
    }
}
