package edu.library.service;

import edu.library.model.User;
import edu.library.util.JPAUtil;
import edu.library.util.PasswordUtil;
import edu.library.util.Tx;
import jakarta.persistence.EntityManager;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Members, registration and first-run setup (Module 1, FR-01 / FR-06). */
public class UserService {

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    public static final int MIN_PASSWORD = 8;

    public List<User> search(String q) {
        String s = q == null ? "" : q.trim().toLowerCase();
        String jpql = "SELECT u FROM User u"
                + (s.isEmpty() ? "" : " WHERE LOWER(u.username) LIKE :l OR LOWER(u.fullName) LIKE :l OR LOWER(u.email) LIKE :l")
                + " ORDER BY u.role, u.fullName";
        try (EntityManager em = JPAUtil.createEntityManager()) {
            var query = em.createQuery(jpql, User.class).setMaxResults(500);
            if (!s.isEmpty()) query.setParameter("l", "%" + s + "%");
            return query.getResultList();
        }
    }

    public User find(Integer id) {
        if (id == null) return null;
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.find(User.class, id);
        }
    }

    /** FR-01: self-registration, always as a STUDENT. */
    public List<String> register(String username, String fullName, String email, String password, String confirm) {
        List<String> errors = validate(username, fullName, email, "STUDENT");
        checkPassword(password, confirm, errors);
        if (!errors.isEmpty()) return errors;
        return create(username, fullName, email, "STUDENT", password);
    }

    /** FR-06: the admin adds a member with any role. */
    public List<String> add(String username, String fullName, String email, String role, String password) {
        List<String> errors = validate(username, fullName, email, role);
        checkPassword(password, password, errors);
        if (!errors.isEmpty()) return errors;
        return create(username, fullName, email, role, password);
    }

    /** FR-06: the admin edits name, email, role and status. An admin cannot lock himself out. */
    public List<String> update(Integer actingAdminId, Integer id, String fullName, String email, String role, String status) {
        List<String> errors = validate("placeholder", fullName, email, role);
        if (!"ACTIVE".equals(status) && !"DISABLED".equals(status)) errors.add("Unknown status.");
        if (id != null && id.equals(actingAdminId) && (!"ADMIN".equals(role) || !"ACTIVE".equals(status))) {
            errors.add("You cannot remove your own admin role or disable your own account.");
        }
        if (!errors.isEmpty()) return errors;
        return Tx.run(em -> {
            List<String> errs = new ArrayList<>();
            User u = id == null ? null : em.find(User.class, id);
            if (u == null) { errs.add("Member not found."); return errs; }
            u.setFullName(fullName.trim());
            u.setEmail(blankToNull(email));
            u.setRole(role);
            u.setStatus(status);
            return errs;
        });
    }

    /** The admin sets a new password for a member (e.g. forgotten password). */
    public List<String> resetPassword(Integer id, String password) {
        List<String> errors = new ArrayList<>();
        checkPassword(password, password, errors);
        if (!errors.isEmpty()) return errors;
        return Tx.run(em -> {
            List<String> errs = new ArrayList<>();
            User u = id == null ? null : em.find(User.class, id);
            if (u == null) errs.add("Member not found.");
            else u.setPasswordHash(PasswordUtil.hash(password));
            return errs;
        });
    }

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
        checkPassword(password, confirm, errors);
        if (!errors.isEmpty()) return errors;
        return Tx.run(em -> {
            List<String> errs = new ArrayList<>();
            List<User> admins = em.createQuery("SELECT u FROM User u WHERE u.role = 'ADMIN' AND u.passwordHash = 'CHANGE_ME'",
                    User.class).setLockMode(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE).getResultList();
            if (admins.isEmpty()) { errs.add("Setup is already done."); return errs; }
            for (User a : admins) a.setPasswordHash(PasswordUtil.hash(password));
            return errs;
        });
    }

    private List<String> create(String username, String fullName, String email, String role, String password) {
        return Tx.run(em -> {
            List<String> errs = new ArrayList<>();
            long taken = em.createQuery("SELECT COUNT(u) FROM User u WHERE LOWER(u.username) = :n", Long.class)
                    .setParameter("n", username.trim().toLowerCase()).getSingleResult();
            if (taken > 0) { errs.add("This username is already taken."); return errs; }
            em.persist(new User(username.trim(), PasswordUtil.hash(password), fullName.trim(), blankToNull(email), role));
            return errs;
        });
    }

    private List<String> validate(String username, String fullName, String email, String role) {
        List<String> errors = new ArrayList<>();
        if (username == null || !USERNAME.matcher(username.trim()).matches())
            errors.add("Username: 3 to 50 letters, digits, '.', '_' or '-'.");
        if (fullName == null || fullName.isBlank() || fullName.trim().length() > 120)
            errors.add("Full name is required (max 120 characters).");
        if (email != null && !email.isBlank() && (!EMAIL.matcher(email.trim()).matches() || email.trim().length() > 120))
            errors.add("Email is not valid.");
        if (!User.ROLES.contains(role)) errors.add("Unknown role.");
        return errors;
    }

    private void checkPassword(String password, String confirm, List<String> errors) {
        if (password == null || password.length() < MIN_PASSWORD)
            errors.add("Password must be at least " + MIN_PASSWORD + " characters.");
        else if (!password.equals(confirm)) errors.add("Password confirmation does not match.");
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
