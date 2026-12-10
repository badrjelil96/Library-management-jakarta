package edu.library.service;

import edu.library.model.User;
import edu.library.util.JPAUtil;
import edu.library.util.PasswordUtil;
import edu.library.util.Tx;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.util.ArrayList;
import java.util.List;

/**
 * First-run setup of the admin account.
 * Registration (RegisterServlet) and user management (AdminUsersServlet) use UserDao directly.
 */
public class UserService {

    public static final int MIN_PASSWORD = 8;

    /** True while the admin account still waits for its first password (fresh database). */
    public boolean setupNeeded() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT COUNT(u) FROM User u WHERE u.role = 'ADMIN' AND u.passwordHash = 'CHANGE_ME'", Long.class)
                    .getSingleResult() > 0;
        }
    }

    /** First run: sets the password of the admin account that still has CHANGE_ME. */
    public List<String> completeSetup(String password, String confirm) {
        List<String> errors = new ArrayList<>();
        if (password == null || password.length() < MIN_PASSWORD)
            errors.add("Password must be at least " + MIN_PASSWORD + " characters.");
        else if (!password.equals(confirm)) errors.add("Password confirmation does not match.");
        if (!errors.isEmpty()) return errors;
        return Tx.run(em -> {
            List<String> errs = new ArrayList<>();
            List<User> admins = em.createQuery("SELECT u FROM User u WHERE u.role = 'ADMIN' AND u.passwordHash = 'CHANGE_ME'",
                    User.class).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
            if (admins.isEmpty()) { errs.add("Setup is already done."); return errs; }
            for (User a : admins) a.setPasswordHash(PasswordUtil.hash(password));
            return errs;
        });
    }
}
