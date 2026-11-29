package edu.library.util;

import edu.library.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Who is logged in. The login module (Member 1) stores the User in the
 * session attribute {@value #SESSION_KEY} after a successful login.
 */
public final class CurrentUser {

    public static final String SESSION_KEY = "currentUser";

    private CurrentUser() { }

    /** The logged-in user, or null. */
    public static User get(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) return null;
        Object u = session.getAttribute(SESSION_KEY);
        return u instanceof User user ? user : null;
    }
}
