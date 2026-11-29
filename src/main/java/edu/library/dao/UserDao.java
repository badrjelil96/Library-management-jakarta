package edu.library.dao;

import edu.library.model.User;
import edu.library.util.JpaUtil;
import jakarta.persistence.EntityManager;
import java.util.List;

public class UserDao {
    public User findByUsername(String username) {
        try (EntityManager em = JpaUtil.em()) {
            List<User> list = em.createQuery(
                            "select u from User u where u.username = :n", User.class)
                    .setParameter("n", username).getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    public void updatePasswordHash(Integer id, String hash) {
        try (EntityManager em = JpaUtil.em()) {
            em.getTransaction().begin();
            em.find(User.class, id).setPasswordHash(hash);
            em.getTransaction().commit();
        }
    }
}