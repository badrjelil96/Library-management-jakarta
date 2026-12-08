package edu.library.service;

import edu.library.dao.BookDao;
import edu.library.model.Book;

import java.util.ArrayList;
import java.util.List;

/** Business rules for books (see Requirements Document, section 5). */
public class BookService {

    private final BookDao dao = new BookDao();

    /** Returns a list of error messages; empty list = valid. */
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

    public List<String> addBook(Book book) {
        book.setAvailableCopies(book.getTotalCopies());
        List<String> errors = validate(book);
        if (errors.isEmpty() && dao.findByIsbn(book.getIsbn()) != null) {
            errors.add("A book with this ISBN already exists.");
        }
        if (errors.isEmpty()) dao.save(book);
        return errors;
    }

    /** Edit a book; keeps the number of borrowed copies consistent. */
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

    /** Business rule 4: cannot delete while copies are borrowed. */
    public List<String> deleteBook(Long id) {
        List<String> errors = new ArrayList<>();
        Book book = dao.findById(id);
        if (book == null) {
            errors.add("Book not found.");
        } else if (book.getBorrowedCopies() > 0) {
            errors.add("Cannot delete: " + book.getBorrowedCopies() + " copy(ies) are currently borrowed.");
        } else if (dao.hasHistory(id)) {
            errors.add("Cannot delete: this book has loan or reservation history. Set its copies to 0 instead.");
        } else {
            dao.delete(id);
        }
        return errors;
    }

    public Book getBook(Long id) { return dao.findById(id); }

    public List<Book> search(String title, String author, String category) {
        return dao.search(title, author, category);
    }

    public List<String> getCategories() { return dao.findCategories(); }

    private boolean isBlank(String s) { return s == null || s.isBlank(); }
}
