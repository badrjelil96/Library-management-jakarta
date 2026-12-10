package edu.library.web;

import edu.library.util.UserRules;

import edu.library.dao.UserDao;
import edu.library.model.User;
import edu.library.util.CurrentUser;
import edu.library.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/profile")
public class ProfileServlet extends HttpServlet {
    private final UserDao dao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/views/profile.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        HttpSession s = req.getSession();
        User me = (User) s.getAttribute(CurrentUser.SESSION_KEY);   // fresh: AuthFilter re-reads it
        if ("details".equals(req.getParameter("action"))) {
            String n = req.getParameter("fullName"), e = req.getParameter("email");
            String err = UserRules.checkDetails(n, e);
            if (err != null) req.setAttribute("derr", err);
            else {
                dao.updateDetails(me.getId(), n, e);
                s.setAttribute(CurrentUser.SESSION_KEY, dao.findById(me.getId()));
                req.setAttribute("dok", "Your details were saved.");
            }
            doGet(req, resp);
            return;
        }
        String old = req.getParameter("old"), np = req.getParameter("np"), cf = req.getParameter("cf");
        String err = null;
        if (old == null || np == null || cf == null) err = "All fields are required.";
        else if (!PasswordUtil.verify(old, me.getPasswordHash())) err = "Current password is wrong.";
        else if (np.length() < 8) err = "New password must be at least 8 characters.";
        else if (!np.equals(cf)) err = "Confirmation does not match.";
        else if (np.equals(old)) err = "New password must be different.";

        if (err != null) {
            req.setAttribute("err", err);
        } else {
            dao.updatePasswordHash(me.getId(), PasswordUtil.hash(np));
            s.setAttribute(CurrentUser.SESSION_KEY, dao.findByUsername(me.getUsername()));
            req.setAttribute("ok", "Password changed successfully.");
        }
        doGet(req, resp);
    }
}