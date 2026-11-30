package edu.library.dao;

import edu.library.model.Book;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.ArrayList;
import java.util.List;

public class BookDAO {

    public void save(Book book) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            em.persist(book);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Book book) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            em.merge(book);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long id) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            Book book = em.find(Book.class, id);
            if (book != null) em.remove(book);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Book findById(Long id) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            return em.find(Book.class, id);
        } finally {
            em.close();
        }
    }

    public Book findByIsbn(String isbn) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            List<Book> result = em.createQuery(
                    "SELECT b FROM Book b WHERE b.isbn = :isbn", Book.class)
                    .setParameter("isbn", isbn)
                    .getResultList();
            return result.isEmpty() ? null : result.get(0);
        } finally {
            em.close();
        }
    }

    public List<Book> findAll() {
        return search(null, null, null);
    }

    /** Search/filter by title, author and category (any parameter may be null/blank). */
    public List<Book> search(String title, String author, String category) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            StringBuilder jpql = new StringBuilder("SELECT b FROM Book b WHERE 1=1");
            List<String[]> params = new ArrayList<>();
            if (notBlank(title)) {
                jpql.append(" AND LOWER(b.title) LIKE :title");
                params.add(new String[]{"title", title});
            }
            if (notBlank(author)) {
                jpql.append(" AND LOWER(b.author) LIKE :author");
                params.add(new String[]{"author", author});
            }
            if (notBlank(category)) {
                jpql.append(" AND LOWER(b.category) = :category");
                params.add(new String[]{"category", category});
            }
            jpql.append(" ORDER BY b.title");

            TypedQuery<Book> q = em.createQuery(jpql.toString(), Book.class);
            for (String[] p : params) {
                String value = p[1].trim().toLowerCase();
                q.setParameter(p[0], p[0].equals("category") ? value : "%" + value + "%");
            }
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    public List<String> findCategories() {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            return em.createQuery(
                    "SELECT DISTINCT b.category FROM Book b ORDER BY b.category", String.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
