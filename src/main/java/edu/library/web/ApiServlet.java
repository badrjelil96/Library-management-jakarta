package edu.library.web;

import edu.library.util.JPAUtil;
import edu.library.util.Json;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@WebServlet("/api/*")
public class ApiServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        resp.setContentType("application/json;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        try (EntityManager em = JPAUtil.createEntityManager()) {
            String out = switch (path) {
                case "/books" -> books(req, em);
                case "/stats" -> stats(em, isStaff(req));
                case "/suggest" -> suggest(req, em);
                default -> null;
            };
            if (out == null) { resp.sendError(404); return; }
            resp.getWriter().write(out);
        } catch (RuntimeException e) {
            getServletContext().log("API error", e);
            resp.sendError(500);
        }
    }

    @SuppressWarnings("unchecked")
    private String books(HttpServletRequest req, EntityManager em) {
        String q = s(req.getParameter("q")), cat = s(req.getParameter("cat"));
        boolean only = "1".equals(req.getParameter("only"));
        int page = clamp(num(req.getParameter("page")), 0, 100000);
        int size = req.getParameter("size") == null ? 24 : clamp(num(req.getParameter("size")), 1, 60);
        List<Long> ids = ids(req.getParameter("ids"));
        if (ids != null && ids.isEmpty()) {
            return "{\"total\":0,\"page\":" + page + ",\"hasMore\":false,\"cats\":[],\"items\":[]}";
        }

        StringBuilder base = new StringBuilder(" where 1=1");
        if (!q.isEmpty()) base.append(" and (title like :q or author like :q or isbn like :q)");
        if (only) base.append(" and available_copies > 0");
        if (ids != null) base.append(" and id in (:ids)");
        String where = base + (cat.isEmpty() ? "" : " and category = :c");

        String order = switch (String.valueOf(req.getParameter("sort"))) {
            case "author" -> "author, title";
            case "avail" -> "available_copies desc, title";
            case "new" -> "id desc";
            default -> "title";
        };

        long total = n(bind(em.createNativeQuery("select count(*) from books" + where), q, cat, ids).getSingleResult());
        List<Object[]> rows = bind(em.createNativeQuery(
                "select id, title, author, isbn, category, total_copies, available_copies from books"
                        + where + " order by " + order), q, cat, ids)
                .setFirstResult(page * size).setMaxResults(size).getResultList();
        List<Object[]> facets = bind(em.createNativeQuery(
                        "select category, count(*) from books" + base + " group by category order by category"),
                q, null, ids).getResultList();

        StringBuilder j = new StringBuilder("{");
        j.append("\"total\":").append(total).append(",\"page\":").append(page)
                .append(",\"hasMore\":").append((long) (page + 1) * size < total).append(",\"cats\":[");
        for (int i = 0; i < facets.size(); i++) {
            Object[] f = facets.get(i);
            if (i > 0) j.append(',');
            j.append("{\"name\":").append(Json.q(f[0])).append(",\"n\":").append(n(f[1])).append('}');
        }
        j.append("],\"items\":[");
        for (int i = 0; i < rows.size(); i++) {
            Object[] r = rows.get(i);
            if (i > 0) j.append(',');
            j.append("{\"id\":").append(n(r[0]))
                    .append(",\"title\":").append(Json.q(r[1]))
                    .append(",\"author\":").append(Json.q(r[2]))
                    .append(",\"isbn\":").append(Json.q(r[3]))
                    .append(",\"cat\":").append(Json.q(r[4]))
                    .append(",\"total\":").append(n(r[5]))
                    .append(",\"avail\":").append(n(r[6])).append('}');
        }
        return j.append("]}").toString();
    }

    @SuppressWarnings("unchecked")
    private String stats(EntityManager em, boolean staff) {
        // The number of members is staff information (the dashboard shows it to staff only).
        Long users = staff ? n(em.createNativeQuery("select count(*) from users").getSingleResult()) : null;
        Object[] b = (Object[]) em.createNativeQuery(
                "select count(*), coalesce(sum(total_copies),0), "
                        + "coalesce(sum(total_copies - available_copies),0) from books").getSingleResult();
        long titles = n(b[0]), copies = n(b[1]), borrowed = n(b[2]);
        int pct = copies > 0 ? (int) (borrowed * 100 / copies) : 0;
        List<Object[]> cats = em.createNativeQuery(
                "select category, count(*) from books group by category order by count(*) desc limit 8").getResultList();
        List<Object[]> hot = em.createNativeQuery(
                "select id, title, author, total_copies - available_copies from books "
                        + "where available_copies < total_copies "
                        + "order by total_copies - available_copies desc, title limit 5").getResultList();
        List<Object[]> fresh = em.createNativeQuery(
                "select id, title, author, category from books order by id desc limit 6").getResultList();

        StringBuilder j = new StringBuilder("{");
        if (users != null) j.append("\"users\":").append(users).append(',');
        j.append("\"titles\":").append(titles)
                .append(",\"copies\":").append(copies).append(",\"borrowed\":").append(borrowed)
                .append(",\"pct\":").append(pct).append(",\"cats\":[");
        for (int i = 0; i < cats.size(); i++) {
            if (i > 0) j.append(',');
            j.append("{\"name\":").append(Json.q(cats.get(i)[0])).append(",\"n\":").append(n(cats.get(i)[1])).append('}');
        }
        j.append("],\"hot\":[");
        for (int i = 0; i < hot.size(); i++) {
            Object[] r = hot.get(i);
            if (i > 0) j.append(',');
            j.append("{\"id\":").append(n(r[0])).append(",\"title\":").append(Json.q(r[1]))
                    .append(",\"author\":").append(Json.q(r[2])).append(",\"out\":").append(n(r[3])).append('}');
        }
        j.append("],\"fresh\":[");
        for (int i = 0; i < fresh.size(); i++) {
            Object[] r = fresh.get(i);
            if (i > 0) j.append(',');
            j.append("{\"id\":").append(n(r[0])).append(",\"title\":").append(Json.q(r[1]))
                    .append(",\"author\":").append(Json.q(r[2])).append(",\"cat\":").append(Json.q(r[3])).append('}');
        }
        return j.append("]}").toString();
    }

    @SuppressWarnings("unchecked")
    private String suggest(HttpServletRequest req, EntityManager em) {
        String q = s(req.getParameter("q"));
        if (q.length() < 2) return "{\"items\":[]}";
        List<Object[]> rows = em.createNativeQuery(
                        "select id, title, author from books where title like :q or author like :q order by title limit 6")
                .setParameter("q", "%" + like(q) + "%").getResultList();
        StringBuilder j = new StringBuilder("{\"items\":[");
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) j.append(',');
            j.append("{\"id\":").append(n(rows.get(i)[0])).append(",\"title\":").append(Json.q(rows.get(i)[1]))
                    .append(",\"author\":").append(Json.q(rows.get(i)[2])).append('}');
        }
        return j.append("]}").toString();
    }

    private static Query bind(Query qr, String q, String c, List<Long> ids) {
        if (q != null && !q.isEmpty()) qr.setParameter("q", "%" + like(q) + "%");
        if (c != null && !c.isEmpty()) qr.setParameter("c", c);
        if (ids != null) qr.setParameter("ids", ids);
        return qr;
    }

    private static String like(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static List<Long> ids(String raw) {
        if (raw == null) return null;
        List<Long> out = new ArrayList<>();
        for (String p : raw.split(",")) {
            p = p.trim();
            if (p.matches("\\d{1,12}") && out.size() < 200) out.add(Long.parseLong(p));
        }
        return out;
    }

    private static String s(String v) {
        if (v == null) return "";
        v = v.trim();
        return v.length() > 100 ? v.substring(0, 100) : v;
    }

    private static int num(String v) {
        try { return v == null ? 0 : Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return 0; }
    }

    private static boolean isStaff(HttpServletRequest req) {
        edu.library.model.User u = edu.library.util.CurrentUser.get(req);
        return u != null && ("ADMIN".equals(u.getRole()) || "LIBRARIAN".equals(u.getRole()));
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private static long n(Object o) { return o == null ? 0 : ((Number) o).longValue(); }
}