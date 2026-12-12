
package edu.library.dao;

import edu.library.model.Book;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.ArrayList;
import java.util.List;

public class BookDao {

    public void save(Book book) {
        if (book == null) {
            throw new IllegalArgumentException("Book cannot be null.");
        }

        EntityManager em = JPAUtil.createEntityManager();

        try {
            em.getTransaction().begin();
            em.persist(book);
            em.getTransaction().commit();

        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;

        } finally {
            em.close();
        }
    }

    public Book findById(Long id) {
        if (id == null || id <= 0) {
            return null;
        }

        EntityManager em = JPAUtil.createEntityManager();

        try {
            return em.find(Book.class, id);
        } finally {
            em.close();
        }
    }

    public Book findByIsbn(String isbn) {
        if (isbn == null || isbn.isBlank()) {
            return null;
        }

        EntityManager em = JPAUtil.createEntityManager();

        try {
            List<Book> result = em.createQuery(
                            "SELECT b FROM Book b WHERE b.isbn = :isbn",
                            Book.class)
                    .setParameter("isbn", isbn.trim())
                    .getResultList();

            return result.isEmpty() ? null : result.get(0);

        } finally {
            em.close();
        }
    }

    public List<Book> findAll() {
        return search(null, null, null);
    }

    public record Page(List<Book> books, long total) { }

    public List<Book> search(
            String title,
            String author,
            String category) {

        return search(
                title,
                author,
                category,
                0,
                Integer.MAX_VALUE
        ).books();
    }

    public Page search(
            String title,
            String author,
            String category,
            int page,
            int size) {

        EntityManager em = JPAUtil.createEntityManager();

        try {
            StringBuilder where = new StringBuilder(" WHERE 1=1");
            List<String[]> params = new ArrayList<>();

            if (notBlank(title)) {
                where.append(" AND LOWER(b.title) LIKE :title ESCAPE '!'");
                params.add(new String[]{"title", title});
            }

            if (notBlank(author)) {
                where.append(" AND LOWER(b.author) LIKE :author ESCAPE '!'");
                params.add(new String[]{"author", author});
            }

            if (notBlank(category)) {
                where.append(" AND LOWER(b.category) = :category");
                params.add(new String[]{"category", category});
            }

            TypedQuery<Book> q = em.createQuery(
                    "SELECT b FROM Book b" + where
                            + " ORDER BY b.title, b.id",
                    Book.class
            );

            TypedQuery<Long> countQuery = em.createQuery(
                    "SELECT COUNT(b) FROM Book b" + where,
                    Long.class
            );

            for (String[] p : params) {
                String value = p[1].trim().toLowerCase();

                String v = p[0].equals("category")
                        ? value
                        : "%" + value
                        .replace("!", "!!")
                        .replace("%", "!%")
                        .replace("_", "!_")
                        + "%";

                q.setParameter(p[0], v);
                countQuery.setParameter(p[0], v);
            }

            if (size != Integer.MAX_VALUE) {
                int safePage = Math.max(0, page);
                int safeSize = Math.max(1, Math.min(size, 100));

                long offset = (long) safePage * safeSize;

                q.setFirstResult(
                        (int) Math.min(offset, Integer.MAX_VALUE)
                );

                q.setMaxResults(safeSize);
            }

            List<Book> books = q.getResultList();

            long total = size == Integer.MAX_VALUE
                    ? books.size()
                    : countQuery.getSingleResult();

            return new Page(books, total);

        } finally {
            em.close();
        }
    }

    public List<String> findCategories() {
        EntityManager em = JPAUtil.createEntityManager();

        try {
            return em.createQuery(
                    "SELECT DISTINCT b.category FROM Book b ORDER BY b.category",
                    String.class
            ).getResultList();

        } finally {
            em.close();
        }
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
