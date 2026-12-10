package edu.library.filter;

import edu.library.dao.UserDao;
import edu.library.model.User;
import edu.library.util.CurrentUser;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Every page except login/register/setup needs an active user; /admin/* needs staff, /admin/users an admin.
 * Every POST from a logged-in user must carry the session's CSRF token (hidden field "csrf"),
 * so another website cannot make a member borrow, return, pay or delete without knowing it.
 */
@WebFilter("/*")
public class AuthFilter implements Filter {
    /** Session attribute holding the CSRF token; forms send it as the "csrf" parameter. */
    public static final String CSRF = "csrf";
    private static final SecureRandom RND = new SecureRandom();

    @Override
    public void doFilter(ServletRequest rq, ServletResponse rs, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) rq;
        HttpServletResponse resp = (HttpServletResponse) rs;
        // Before any getParameter(): the body must be read as UTF-8, not ISO-8859-1.
        if (req.getCharacterEncoding() == null) req.setCharacterEncoding("UTF-8");
        String path = req.getRequestURI().substring(req.getContextPath().length());

        if (path.equals("/login") || path.equals("/login.jsp") || path.equals("/logout")
                || path.equals("/register") || path.equals("/setup")
                || path.startsWith("/assets/")) {
            chain.doFilter(rq, rs);
            return;
        }
        HttpSession s = req.getSession(false);
        User u = s == null ? null : (User) s.getAttribute(CurrentUser.SESSION_KEY);
        // Read the account again: a disabled account or a changed role must apply at once,
        // not only after the next login (and Profile needs the current password hash).
        User now = u == null ? null : new UserDao().findById(u.getId());
        if (now == null || !"ACTIVE".equals(now.getStatus())) {
            if (s != null) s.invalidate();
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        s.setAttribute(CurrentUser.SESSION_KEY, now);
        u = now;
        boolean admin = "ADMIN".equals(u.getRole());
        boolean staff = admin || "LIBRARIAN".equals(u.getRole());
        if ((path.startsWith("/admin/users") && !admin) || (path.startsWith("/admin/") && !staff)) {
            resp.sendError(403, "Staff only.");
            return;
        }
        String token = (String) s.getAttribute(CSRF);
        if (token == null) { token = new BigInteger(130, RND).toString(32); s.setAttribute(CSRF, token); }
        if ("POST".equalsIgnoreCase(req.getMethod())) {
            String sent = req.getParameter(CSRF);
            if (sent == null || !MessageDigest.isEqual(sent.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
                resp.sendError(403, "Invalid form token. Reload the page and try again.");
                return;
            }
        }
        resp.setHeader("Cache-Control", "no-store");
        chain.doFilter(rq, rs);
    }
}