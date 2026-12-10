package edu.library.web;

import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

@WebServlet("/admin/export")
public class ExportServlet extends HttpServlet {
    @Override
    @SuppressWarnings("unchecked")
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/csv;charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=\"books.csv\"");
        PrintWriter w = resp.getWriter();
        w.write('\uFEFF');
        w.println("Title,Author,ISBN,Category,Total,Available");
        try (EntityManager em = JPAUtil.createEntityManager()) {
            List<Object[]> rows = em.createNativeQuery(
                    "select title, author, isbn, category, total_copies, available_copies "
                            + "from books order by title").getResultList();
            for (Object[] r : rows) {
                w.println(String.join(",", cell(r[0]), cell(r[1]), cell(r[2]), cell(r[3]), cell(r[4]), cell(r[5])));
            }
        }
    }

    private static String cell(Object o) {
        String s = o == null ? "" : o.toString();
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;   // blocks spreadsheet formulas
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}