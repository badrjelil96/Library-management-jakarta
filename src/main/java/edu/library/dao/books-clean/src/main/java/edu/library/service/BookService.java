package edu.library.service;

import edu.library.dao.BookDao;
import edu.library.model.Book;

import java.util.ArrayList;
import java.util.List;

/** Business rules for books (see the Requirements Document, section 5). */
public class BookService {

    private final BookDao dao = new BookDao();

    /**
     * Checks the fields of a book.
     *
     * @return the list of error messages; an empty list means the book is valid
     */
    public List<String> validate(Book b) {
        List<String> errors = new ArrayList<>();
        if (isBlank(b.getTitle()))    errors.add("Title is required.");
        if (isBlank(b.getAuthor()))   errors.add("Author is required.");
        if (isBlank(b.getIsbn()))     errors.add("ISBN is required.");
        if (isBlank(b.getCategory())) errors.add("Category is required.");
        if (b.getTotalCopies() < 0)   errors.add("Copies cannot be negative.");
        if (b.getAvailableCopies() < 0) {
            errors.add("Total copies cannot be less than the copies currently borrowed.");
        }
        return errors;
    }

    /**
     * Adds a new book. All copies start as available, and the ISBN must be unique.
     *
     * @return the list of error messages; empty if the book was saved
     */
    public List<String> addBook(Book book) {
        book.setAvailableCopies(book.getTotalCopies());
        List<String> errors = validate(book);
        if (errors.isEmpty() && dao.findByIsbn(book.getIsbn()) != null) {
            errors.add("A book with this ISBN already exists.");
        }
        if (errors.isEmpty()) dao.save(book);
        return errors;
    }

    /**
     * Edits a book. The number of borrowed copies is kept, so changing the total
     * also changes the available copies by the same amount (otherwise a loan in
     * progress could be "forgotten").
     *
     * @return the list of error messages; empty if the book was updated
     */
    public List<String> updateBook(Long id, String title, String author, String isbn,
                                   String category, int newTotal) {
        List<String> errors = new ArrayList<>();
        Book existing = dao.findById(id);
        if (existing == null) {
            errors.add("Book not found.");
            return errors;
        }
        int borrowed = existing.getBorrowedCopies();

        existing.setTitle(title);
        existing.setAuthor(author);
        existing.setIsbn(isbn);
        existing.setCategory(category);
        existing.setTotalCopies(newTotal);
        existing.setAvailableCopies(newTotal - borrowed);

        errors.addAll(validate(existing));
        Book sameIsbn = dao.findByIsbn(isbn);
        if (sameIsbn != null && !sameIsbn.getId().equals(id)) {
            errors.add("Another book already uses this ISBN.");
        }
        if (errors.isEmpty()) dao.update(existing);
        return errors;
    }

    /**
     * Deletes a book, unless some of its copies are currently borrowed
     * (business rule 4).
     *
     * @return the list of error messages; empty if the book was deleted
     */
    public List<String> deleteBook(Long id) {
        List<String> errors = new ArrayList<>();
        Book book = dao.findById(id);
        if (book == null) {
            errors.add("Book not found.");
        } else if (book.getBorrowedCopies() > 0) {
            errors.add("Cannot delete: " + book.getBorrowedCopies() + " copy(ies) are currently borrowed.");
        } else {
            dao.delete(id);
        }
        return errors;
    }

    /** The book with this id, or null. */
    public Book getBook(Long id) { return dao.findById(id); }

    /** Searches books by title, author and category; blank filters are ignored. */
    public List<Book> search(String title, String author, String category) {
        return dao.search(title, author, category);
    }

    /** The categories in use, for the category filter. */
    public List<String> getCategories() { return dao.findCategories(); }

    private boolean isBlank(String s) { return s == null || s.isBlank(); }
}
