package edu.library.web;

import edu.library.dao.UserDao;
import edu.library.model.User;
import edu.library.util.CurrentUser;
import edu.library.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {
    private static final int MAX_FAILS = 5;
    private static final long LOCK_MS = 5 * 60_000L;
    private static final int MAX_KEYS = 10_000;
    private static final Map<String, long[]> FAILS = new ConcurrentHashMap<>(); // [count, lockedUntil, lastFail]

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        HttpSession s = req.getSession(false);
        if (s != null && s.getAttribute(CurrentUser.SESSION_KEY) != null) {
            resp.sendRedirect(req.getContextPath() + "/dashboard");
            return;
        }
        req.getRequestDispatcher("/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String username = req.getParameter("username") == null ? "" : req.getParameter("username").trim();
        if (username.length() > 50) username = username.substring(0, 50);
        String password = req.getParameter("password");
        // Count failures per username AND client address: someone else typing a wrong password
        // for your username must not lock you out (5 tries -> 5 min, for that address only).
        String key = username.toLowerCase() + "|" + req.getRemoteAddr();
        long now = System.currentTimeMillis();

        long[] f = FAILS.get(key);
        if (f != null && f[1] > now) {
            long min = (f[1] - now) / 60_000 + 1;
            fail(req, resp, "Too many attempts. Try again in " + min + " min.");
            return;
        }
        User user = username.isEmpty() ? null : new UserDao().findByUsername(username);
        if (user != null && "ACTIVE".equals(user.getStatus())
                && PasswordUtil.verify(password, user.getPasswordHash())) {
            FAILS.remove(key);
            // New session id after login (prevents session fixation). Only when a session exists:
            // changeSessionId() throws (HTTP 500) for a request without one.
            if (req.getSession(false) != null) req.changeSessionId();
            req.getSession().setAttribute(CurrentUser.SESSION_KEY, user);
            resp.sendRedirect(req.getContextPath() + "/dashboard");
            return;
        }
        // Too many entries: drop only those not locked and quiet for LOCK_MS. Clearing the whole map
        // (as before) let an attacker unlock every account by trying 10 000 made-up usernames.
        if (FAILS.size() > MAX_KEYS) FAILS.values().removeIf(v -> v[1] <= now && now - v[2] > LOCK_MS);
        long[] c = FAILS.computeIfAbsent(key, k -> new long[3]);
        synchronized (c) {
            if (now - c[2] > LOCK_MS) c[0] = 0;          // old failures are forgotten after 5 min
            c[2] = now;
            if (++c[0] >= MAX_FAILS) { c[1] = now + LOCK_MS; c[0] = 0; }
        }
        fail(req, resp, "Wrong username or password");
    }

    private void fail(HttpServletRequest req, HttpServletResponse resp, String msg)
            throws ServletException, IOException {
        req.setAttribute("error", msg);
        req.getRequestDispatcher("/login.jsp").forward(req, resp);
    }
}