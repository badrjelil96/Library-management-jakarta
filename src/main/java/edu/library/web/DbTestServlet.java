package edu.library.web;

import edu.library.model.User;
import edu.library.util.JpaUtil;
import jakarta.persistence.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.List;

@WebServlet("/db-test")
public class DbTestServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain;charset=UTF-8");
        try (EntityManager em = JpaUtil.em()) {
            List<User> users = em.createQuery("select u from User u", User.class).getResultList();
            resp.getWriter().println("Database connected. Users found: " + users.size());
            for (User u : users) {
                resp.getWriter().println(u.getUsername() + " (" + u.getRole() + ")");
            }
        } catch (Exception e) {
            resp.getWriter().println("Connection failed: " + e);
        }
    }
}