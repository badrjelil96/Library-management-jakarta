package edu.library.dao;

import edu.library.model.User;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;
import java.util.List;

public class UserDao {

    public User findByUsername(String username) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<User> list = em.createQuery(
                            "select u from User u where u.username = :n", User.class)
                    .setParameter("n", username).getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    /** The user as stored now, or null. Used on every request to see role and status changes at once. */
    public User findById(Integer id) {
        if (id == null) return null;
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.find(User.class, id);
        }
    }

    /** Name and email of a member (email may be empty: stored as NULL). */
    public void updateDetails(int id, String fullName, String email) {
        String e = email == null || email.isBlank() ? null : email.trim();
        exec("update users set full_name = ?1, email = ?2 where id = ?3", fullName.trim(), e, id);
    }

    public void updatePasswordHash(Integer id, String hash) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            em.getTransaction().begin();
            em.find(User.class, id).setPasswordHash(hash);
            em.getTransaction().commit();
        }
    }

    public boolean isActive(Integer id) {
        if (id == null) return false;
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<?> r = em.createNativeQuery("select status from users where id = ?1")
                    .setParameter(1, id).getResultList();
            return !r.isEmpty() && "ACTIVE".equals(r.get(0));
        }
    }

    public boolean usernameExists(String username) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            Number n = (Number) em.createNativeQuery("select count(*) from users where username = ?1")
                    .setParameter(1, username).getSingleResult();
            return n.longValue() > 0;
        }
    }

    @SuppressWarnings("unchecked")
    public List<Object[]> search(String q, String role) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            boolean hasQ = q != null && !q.isBlank(), hasR = role != null && !role.isBlank();
            StringBuilder sql = new StringBuilder(
                    "select id, username, full_name, email, role, status from users where 1=1");
            if (hasQ) sql.append(" and (username like :q or full_name like :q or email like :q)");
            if (hasR) sql.append(" and role = :r");
            sql.append(" order by id desc");
            var query = em.createNativeQuery(sql.toString());
            if (hasQ) query.setParameter("q", "%" + q.trim() + "%");
            if (hasR) query.setParameter("r", role);
            return query.getResultList();
        }
    }

    public void create(String username, String hash, String fullName, String email, String role) {
        if (email == null || email.isBlank()) {
            exec("insert into users (username, password_hash, full_name, role, status) "
                    + "values (?1, ?2, ?3, ?4, 'ACTIVE')", username, hash, fullName, role);
        } else {
            exec("insert into users (username, password_hash, full_name, email, role, status) "
                    + "values (?1, ?2, ?3, ?4, ?5, 'ACTIVE')", username, hash, fullName, email, role);
        }
    }

    public void setStatus(int id, String status) { exec("update users set status = ?1 where id = ?2", status, id); }
    public void setRole(int id, String role)     { exec("update users set role = ?1 where id = ?2", role, id); }
    public void setPassword(int id, String hash) { exec("update users set password_hash = ?1 where id = ?2", hash, id); }

    private void exec(String sql, Object... params) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            em.getTransaction().begin();
            try {
                var q = em.createNativeQuery(sql);
                for (int i = 0; i < params.length; i++) q.setParameter(i + 1, params[i]);
                q.executeUpdate();
                em.getTransaction().commit();
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) em.getTransaction().rollback();
                throw e;
            }
        }
    }
}