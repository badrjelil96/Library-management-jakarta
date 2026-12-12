
package edu.library.dao;

import edu.library.model.User;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class UserDao {

    public User findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }

        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<User> list = em.createQuery(
                            "SELECT u FROM User u WHERE u.username = :n",
                            User.class)
                    .setParameter("n", username.trim())
                    .getResultList();

            return list.isEmpty() ? null : list.get(0);
        }
    }

    /**
     * Returns the latest user data from the database.
     */
    public User findById(Integer id) {
        if (id == null) return null;

        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.find(User.class, id);
        }
    }

    /**
     * Updates member name and email.
     */
    public void updateDetails(int id, String fullName, String email) {

        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name cannot be empty.");
        }

        String e = email == null || email.isBlank()
                ? null : email.trim();

        exec(
                "UPDATE users SET full_name = ?1, email = ?2 WHERE id = ?3",
                fullName.trim(), e, id
        );
    }

    /**
     * Updates password hash safely.
     */
    public void updatePasswordHash(Integer id, String hash) {

        if (id == null) {
            throw new IllegalArgumentException("User ID cannot be null.");
        }

        if (hash == null || hash.isBlank()) {
            throw new IllegalArgumentException("Password hash cannot be empty.");
        }

        try (EntityManager em = JPAUtil.createEntityManager()) {
            try {
                em.getTransaction().begin();

                User user = em.find(User.class, id);

                if (user == null) {
                    throw new IllegalArgumentException("User not found.");
                }

                user.setPasswordHash(hash);

                em.getTransaction().commit();

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
                throw e;
            }
        }
    }

    public boolean isActive(Integer id) {
        if (id == null) return false;

        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<?> result = em.createNativeQuery(
                            "SELECT status FROM users WHERE id = ?1")
                    .setParameter(1, id)
                    .getResultList();

            return !result.isEmpty()
                    && "ACTIVE".equals(result.get(0));
        }
    }

    public boolean usernameExists(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }

        try (EntityManager em = JPAUtil.createEntityManager()) {
            Number count = (Number) em.createNativeQuery(
                            "SELECT COUNT(*) FROM users WHERE username = ?1")
                    .setParameter(1, username.trim())
                    .getSingleResult();

            return count.longValue() > 0;
        }
    }

    @SuppressWarnings("unchecked")
    public List<Object[]> search(String q, String role) {

        try (EntityManager em = JPAUtil.createEntityManager()) {

            boolean hasQ = q != null && !q.isBlank();
            boolean hasR = role != null && !role.isBlank();

            StringBuilder sql = new StringBuilder(
                    "SELECT id, username, full_name, email, role, status " +
                            "FROM users WHERE 1=1"
            );

            if (hasQ) {
                sql.append(
                        " AND (username LIKE :q OR full_name LIKE :q OR email LIKE :q)"
                );
            }

            if (hasR) {
                sql.append(" AND role = :r");
            }

            sql.append(" ORDER BY id DESC");

            var query = em.createNativeQuery(sql.toString());

            if (hasQ) {
                query.setParameter("q", "%" + q.trim() + "%");
            }

            if (hasR) {
                query.setParameter("r", role.trim());
            }

            return query.getResultList();
        }
    }

    /**
     * Creates a new active user.
     */
    public void create(
            String username,
            String hash,
            String fullName,
            String email,
            String role) {

        if (username == null || username.isBlank()
                || hash == null || hash.isBlank()
                || fullName == null || fullName.isBlank()
                || role == null || role.isBlank()) {
            throw new IllegalArgumentException(
                    "Required user information is missing."
            );
        }

        String e = email == null || email.isBlank()
                ? null : email.trim();

        if (e == null) {
            exec(
                    "INSERT INTO users " +
                            "(username, password_hash, full_name, role, status) " +
                            "VALUES (?1, ?2, ?3, ?4, 'ACTIVE')",
                    username.trim(), hash, fullName.trim(), role
            );
        } else {
            exec(
                    "INSERT INTO users " +
                            "(username, password_hash, full_name, email, role, status) " +
                            "VALUES (?1, ?2, ?3, ?4, ?5, 'ACTIVE')",
                    username.trim(), hash, fullName.trim(), e, role
            );
        }
    }

    public void setStatus(int id, String status) {
        exec(
                "UPDATE users SET status = ?1 WHERE id = ?2",
                status, id
        );
    }

    public void setRole(int id, String role) {
        exec(
                "UPDATE users SET role = ?1 WHERE id = ?2",
                role, id
        );
    }

    public void setPassword(int id, String hash) {
        if (hash == null || hash.isBlank()) {
            throw new IllegalArgumentException("Password hash cannot be empty.");
        }

        exec(
                "UPDATE users SET password_hash = ?1 WHERE id = ?2",
                hash, id
        );
    }

    /**
     * Executes a native SQL update inside a transaction.
     */
    private void exec(String sql, Object... params) {

        try (EntityManager em = JPAUtil.createEntityManager()) {

            try {
                em.getTransaction().begin();

                var query = em.createNativeQuery(sql);

                for (int i = 0; i < params.length; i++) {
                    query.setParameter(i + 1, params[i]);
                }

                query.executeUpdate();

                em.getTransaction().commit();

            } catch (RuntimeException e) {

                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }
}
