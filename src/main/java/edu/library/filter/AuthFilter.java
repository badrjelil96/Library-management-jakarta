package edu.library.filter;

import edu.library.dao.UserDao;
import edu.library.model.User;
import edu.library.util.CurrentUser;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebFilter("/*")
public class AuthFilter implements Filter {
    private final UserDao users = new UserDao();

    @Override
    public void doFilter(ServletRequest rq, ServletResponse rs, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) rq;
        HttpServletResponse resp = (HttpServletResponse) rs;
        String path = req.getRequestURI().substring(req.getContextPath().length());

        if (path.equals("/login") || path.equals("/login.jsp") || path.equals("/logout")
                || path.equals("/register") || path.startsWith("/assets/")) {
            chain.doFilter(rq, rs);
            return;
        }
        HttpSession s = req.getSession(false);
        User u = s == null ? null : (User) s.getAttribute(CurrentUser.SESSION_KEY);
        if (u == null || !users.isActive(u.getId())) {
            if (s != null) s.invalidate();
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        boolean admin = "ADMIN".equals(u.getRole());
        boolean staff = admin || "LIBRARIAN".equals(u.getRole());
        if ((path.startsWith("/admin/users") && !admin) || (path.startsWith("/admin/") && !staff)) {
            resp.sendError(403, "This page is for staff only.");
            return;
        }
        resp.setHeader("Cache-Control", "no-store");
        chain.doFilter(rq, rs);
    }
}