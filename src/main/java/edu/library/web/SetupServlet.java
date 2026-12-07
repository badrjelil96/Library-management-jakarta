package edu.library.web;

import edu.library.dao.UserDao;
import edu.library.model.User;
import edu.library.util.PasswordUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/setup")
public class SetupServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain;charset=UTF-8");
        UserDao dao = new UserDao();
        User admin = dao.findByUsername("student1");
        if (admin != null && "CHANGE_ME".equals(admin.getPasswordHash())) {
            dao.updatePasswordHash(admin.getId(), PasswordUtil.hash("admin123"));
            resp.getWriter().println("Admin password set to: admin123");
        } else {
            resp.getWriter().println("Nothing to do.");
        }
    }
}