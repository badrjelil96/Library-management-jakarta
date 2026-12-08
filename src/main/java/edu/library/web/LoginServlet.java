package edu.library.web;

import edu.library.dao.UserDao;
import edu.library.model.User;
import edu.library.util.CurrentUser;
import edu.library.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {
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
        String username = req.getParameter("username");
        String password = req.getParameter("password");
        User user = username == null ? null : new UserDao().findByUsername(username.trim());
        if (user != null && "ACTIVE".equals(user.getStatus())
                && PasswordUtil.verify(password, user.getPasswordHash())) {
            // New session id after login (prevents session fixation).
            if (req.getSession(false) != null) req.changeSessionId();
            req.getSession().setAttribute(CurrentUser.SESSION_KEY, user);
            resp.sendRedirect(req.getContextPath() + "/dashboard");
        } else {
            req.setAttribute("error", "Wrong username or password");
            req.getRequestDispatcher("/login.jsp").forward(req, resp);
        }
    }
}