package edu.library.web;

import edu.library.service.UserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * First start only: the person installing the system chooses the admin password.
 * Works only while the admin account still has the placeholder CHANGE_ME from library_db.sql;
 * afterwards /setup answers 404. No password is written in the code or the SQL script.
 */
@WebServlet("/setup")
public class SetupServlet extends HttpServlet {

    private final UserService service = new UserService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!service.setupNeeded()) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
        req.getRequestDispatcher("/WEB-INF/views/setup.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!service.setupNeeded()) { resp.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
        List<String> errors = service.completeSetup(req.getParameter("password"), req.getParameter("confirm"));
        if (errors.isEmpty()) {
            req.setAttribute("info", "Admin password saved. Log in with the username admin.");
            req.getRequestDispatcher("/login.jsp").forward(req, resp);
            return;
        }
        req.setAttribute("errors", errors);
        req.getRequestDispatcher("/WEB-INF/views/setup.jsp").forward(req, resp);
    }
}
