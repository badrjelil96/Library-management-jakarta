package edu.library.service;

import edu.library.dao.BookDao;
import edu.library.model.Book;

import edu.library.util.Tx;
import jakarta.persistence.EntityManager;
import jakarta.persistence.FlushModeType;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Business rules for books (see Requirements Document, section 5). */
public class BookService {

    private final BookDao dao = new BookDao();

    /** Column sizes of the books table (database/library_db.sql); longer text would fail in MySQL. */
    static final int MAX_TITLE = 200, MAX_AUTHOR = 150, MAX_ISBN = 20, MAX_CATEGORY = 80;
    /** Upper bound for copies of one title (keeps typing mistakes such as 50000 out). */
    static final int MAX_COPIES = 1000;

    /** Test seam: called with the EntityManager right after an edit/delete transaction begins. */
    private Consumer<EntityManager> transactionStarted = em -> { };

    void onTransactionStarted(Consumer<EntityManager> listener) {
        this.transactionStarted = listener;
    }

    /** Returns a list of error messages; empty list = valid. */
    public List<String> validate(Book b) {
        List<String> errors = new ArrayList<>();
        text(b.getTitle(), "Title", MAX_TITLE, errors);
        text(b.getAuthor(), "Author", MAX_AUTHOR, errors);
        text(b.getIsbn(), "ISBN", MAX_ISBN, errors);
        text(b.getCategory(), "Category", MAX_CATEGORY, errors);
        if (b.getTotalCopies() < 0)   errors.add("Number of copies must be a whole number, 0 or more.");
        else if (b.getTotalCopies() > MAX_COPIES) errors.add("Number of copies cannot be more than " + MAX_COPIES + ".");
        if (b.getTotalCopies() >= 0 && b.getAvailableCopies() < 0) {
            errors.add("Total copies cannot be less than the copies currently borrowed.");
        }
        return errors;
    }

    public List<String> addBook(Book book) {
        trimAll(book);
        book.setAvailableCopies(book.getTotalCopies());
        List<String> errors = validate(book);
        if (errors.isEmpty() && dao.findByIsbn(book.getIsbn()) != null) {
            errors.add("A book with this ISBN already exists.");
        }
        if (!errors.isEmpty()) return errors;
        try {
            dao.save(book);
        } catch (PersistenceException e) {
            // Two librarians adding the same ISBN at the same moment: the UNIQUE key refuses the second.
            if (dao.findByIsbn(book.getIsbn()) == null) throw e;
            errors.add("A book with this ISBN already exists.");
        }
        return errors;
    }

    /**
     * Edit a book; keeps the number of borrowed copies consistent.
     * The book row is locked (same lock as a borrow or return), and the borrowed count is read from
     * the locked row. Otherwise a borrow made while the librarian edits would be overwritten
     * with the old available count.
     */
    public List<String> updateBook(Long id, String title, String author, String isbn,
                                   String category, int newTotal) {
        if (id == null) return new ArrayList<>(List.of("Book not found."));
        return Tx.run(em -> {
            transactionStarted.accept(em);
            List<String> errors = new ArrayList<>();
            Book existing = em.find(Book.class, id, LockModeType.PESSIMISTIC_WRITE);
            if (existing == null) {
                errors.add("Book not found.");
                return errors;
            }
            int borrowed = existing.getBorrowedCopies();

            existing.setTitle(trim(title));
            existing.setAuthor(trim(author));
            existing.setIsbn(trim(isbn));
            existing.setCategory(trim(category));
            existing.setTotalCopies(newTotal);
            existing.setAvailableCopies(newTotal - borrowed);

            errors.addAll(validate(existing));
            if (errors.isEmpty()) {
                long same = em.createQuery("SELECT COUNT(b) FROM Book b WHERE b.isbn = :i AND b.id <> :id", Long.class)
                        .setParameter("i", existing.getIsbn()).setParameter("id", id)
                        .setFlushMode(FlushModeType.COMMIT).getSingleResult();
                if (same > 0) errors.add("Another book already uses this ISBN.");
            }
            return errors;            // Tx commits only when there is no error
        });
    }

    /**
     * Business rule 4: cannot delete while copies are borrowed, nor a book with history
     * (loans or reservations keep a foreign key to it). Checked on the locked row, so a borrow
     * cannot slip in between the check and the delete.
     */
    public List<String> deleteBook(Long id) {
        if (id == null) return new ArrayList<>(List.of("Book not found."));
        return Tx.run(em -> {
            transactionStarted.accept(em);
            List<String> errors = new ArrayList<>();
            Book book = em.find(Book.class, id, LockModeType.PESSIMISTIC_WRITE);
            if (book == null) {
                errors.add("Book not found.");
            } else if (book.getBorrowedCopies() > 0) {
                errors.add("Cannot delete: " + book.getBorrowedCopies() + " copy(ies) are currently borrowed.");
            } else if (hasHistory(em, id)) {
                errors.add("Cannot delete: this book has loan or reservation history. Set its copies to 0 instead.");
            } else {
                em.remove(book);
            }
            return errors;
        });
    }

    private static boolean hasHistory(EntityManager em, Long id) {
        long loans = em.createQuery("SELECT COUNT(r) FROM BorrowRecord r WHERE r.book.id = :b", Long.class)
                .setParameter("b", id).getSingleResult();
        long reservations = em.createQuery("SELECT COUNT(r) FROM Reservation r WHERE r.book.id = :b", Long.class)
                .setParameter("b", id).getSingleResult();
        return loans + reservations > 0;
    }

    public Book getBook(Long id) { return dao.findById(id); }

    public List<Book> search(String title, String author, String category) {
        return dao.search(title, author, category);
    }

    /** One page of the book list (NFR-01: the list stays small with 10 000 books). */
    public BookDao.Page searchPage(String title, String author, String category, int page, int size) {
        return dao.search(title, author, category, page, size);
    }

    public List<String> getCategories() { return dao.findCategories(); }

    private static void text(String v, String label, int max, List<String> errors) {
        if (v == null || v.isBlank()) errors.add(label + " is required.");
        else if (v.trim().length() > max) errors.add(label + " is too long (max " + max + " characters).");
    }

    private static String trim(String s) { return s == null ? null : s.trim(); }

    private static void trimAll(Book b) {
        b.setTitle(trim(b.getTitle()));
        b.setAuthor(trim(b.getAuthor()));
        b.setIsbn(trim(b.getIsbn()));
        b.setCategory(trim(b.getCategory()));
    }
}
