package edu.library.servlet;

import edu.library.model.User;
import edu.library.util.CurrentUser;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

/**
 * TEMPORARY – lets developers test modules before the real login (Member 1) exists.
 * Disabled unless Tomcat is started with -Dlibrary.dev=true. Delete this class
 * once AuthServlet is merged.
 *   GET /dev/login           -> list of users to log in as
 *   GET /dev/login?userId=1  -> log in as that user
 */
@WebServlet("/dev/login")
public class DevLoginServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!Boolean.getBoolean("library.dev")) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        EntityManager em = JPAUtil.createEntityManager();
        try {
            String id = req.getParameter("userId");
            if (id != null) {
                User u = em.find(User.class, Integer.valueOf(id));
                if (u != null) {
                    req.getSession().setAttribute(CurrentUser.SESSION_KEY, u);
                    String home = edu.library.service.BorrowService.isLibrarian(u) ? "/admin/returns" : "/loans/my";
                    resp.sendRedirect(req.getContextPath() + home);
                    return;
                }
            }
            List<User> users = em.createQuery("SELECT u FROM User u ORDER BY u.id", User.class).getResultList();
            resp.setContentType("text/html;charset=UTF-8");
            PrintWriter out = resp.getWriter();
            out.println("<h1>Dev login (temporary)</h1><ul>");
            for (User u : users) {
                out.printf("<li><a href='?userId=%d'>%s – %s</a></li>%n", u.getId(),
                        escape(u.getUsername()), escape(u.getRole()));
            }
            out.println("</ul>");
        } finally {
            em.close();
        }
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
