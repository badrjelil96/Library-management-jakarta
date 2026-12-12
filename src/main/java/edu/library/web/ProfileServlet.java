
package edu.library.web;

import edu.library.util.UserRules;
import edu.library.dao.UserDao;
import edu.library.model.User;
import edu.library.util.CurrentUser;
import edu.library.util.PasswordUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet("/profile")
public class ProfileServlet extends HttpServlet {

    private final UserDao dao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        User me = CurrentUser.get(req);

        if (me == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        req.setAttribute("profileUser", me);
        req.getRequestDispatcher("/WEB-INF/views/profile.jsp")
                .forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        req.setCharacterEncoding("UTF-8");

        HttpSession session = req.getSession(false);
        User me = CurrentUser.get(req);

        if (session == null || me == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        try {
            String action = req.getParameter("action");

            if ("details".equals(action)) {

                String n = req.getParameter("fullName");
                String e = req.getParameter("email");

                n = n == null ? "" : n.trim();
                e = e == null ? "" : e.trim();

                String err = UserRules.checkDetails(n, e);

                if (err != null) {
                    req.setAttribute("derr", err);
                } else {
                    dao.updateDetails(me.getId(), n, e);

                    User updated = dao.findById(me.getId());

                    if (updated == null) {
                        session.invalidate();
                        resp.sendRedirect(req.getContextPath() + "/login");
                        return;
                    }

                    session.setAttribute(CurrentUser.SESSION_KEY, updated);
                    req.setAttribute("dok", "Your details were saved.");
                }

            } else {

                String old = req.getParameter("old");
                String np = req.getParameter("np");
                String cf = req.getParameter("cf");

                String err = null;

                if (old == null || np == null || cf == null
                        || old.isBlank() || np.isBlank() || cf.isBlank()) {
                    err = "All fields are required.";

                } else if (!PasswordUtil.verify(old, me.getPasswordHash())) {
                    err = "Current password is wrong.";

                } else if (np.length() < 8) {
                    err = "New password must be at least 8 characters.";

                } else if (!np.equals(cf)) {
                    err = "Confirmation does not match.";

                } else if (np.equals(old)) {
                    err = "New password must be different.";
                }

                if (err != null) {
                    req.setAttribute("err", err);
                } else {
                    dao.updatePasswordHash(
                            me.getId(),
                            PasswordUtil.hash(np)
                    );

                    User updated = dao.findById(me.getId());

                    if (updated == null) {
                        session.invalidate();
                        resp.sendRedirect(req.getContextPath() + "/login");
                        return;
                    }

                    session.setAttribute(CurrentUser.SESSION_KEY, updated);
                    req.setAttribute("ok", "Password changed successfully.");
                }
            }

        } catch (RuntimeException ex) {
            req.setAttribute("err",
                    "An error occurred. Please try again.");
        }

        doGet(req, resp);
    }
}
