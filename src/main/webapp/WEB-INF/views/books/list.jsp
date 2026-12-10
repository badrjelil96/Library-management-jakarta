<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Book catalogue"); request.setAttribute("active", "books"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<%-- isLibrarian is set by BookServlet (LIBRARIAN or ADMIN). Members search, open details, borrow or reserve. --%>
<div class="loans">
<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>

<form class="card" method="get" action="${pageContext.request.contextPath}/books">
    <input type="text" name="title" placeholder="Title" value="<c:out value='${title}'/>">
    <input type="text" name="author" placeholder="Author" value="<c:out value='${author}'/>">
    <select name="category">
        <option value="">All categories</option>
        <c:forEach var="cat" items="${categories}">
            <option value="<c:out value='${cat}'/>" ${cat.equalsIgnoreCase(category) ? 'selected' : ''}><c:out value="${cat}"/></option>
        </c:forEach>
    </select>
    <button class="btn" type="submit">Search</button>
    <a class="btn btn-light" href="${pageContext.request.contextPath}/books">Reset</a>
    <c:if test="${isLibrarian}"><a class="btn" href="${pageContext.request.contextPath}/books?action=new">+ Add book</a></c:if>
</form>

<div class="table-wrap">
<table>
    <tr><th>Title</th><th>Author</th><th>ISBN</th><th>Category</th><th>Total</th><th>Available</th><th>Borrowed</th><th>Actions</th></tr>
    <c:forEach var="b" items="${books}">
        <tr>
            <td><a href="${pageContext.request.contextPath}/books?action=view&id=${b.id}"><b><c:out value="${b.title}"/></b></a></td>
            <td><c:out value="${b.author}"/></td>
            <td><c:out value="${b.isbn}"/></td>
            <td><c:out value="${b.category}"/></td>
            <td>${b.totalCopies}</td>
            <td><span class="status ${b.availableCopies == 0 ? 'status-OVERDUE' : 'status-RETURNED'}">${b.availableCopies}</span></td>
            <td>${b.borrowedCopies}</td>
            <td><div class="actions">
                <c:choose>
                    <c:when test="${isLibrarian}">
                        <a class="btn btn-light" href="${pageContext.request.contextPath}/books?action=view&id=${b.id}">View</a>
                        <a class="btn btn-light" href="${pageContext.request.contextPath}/books?action=edit&id=${b.id}">Edit</a>
                        <form class="inline" method="post" action="${pageContext.request.contextPath}/books"
                              onsubmit="return confirm('Delete this book?');"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
                            <input type="hidden" name="action" value="delete">
                            <input type="hidden" name="id" value="${b.id}">
                            <button class="btn btn-danger" type="submit">Delete</button>
                        </form>
                    </c:when>
                    <c:otherwise>
                        <%-- The details page offers Borrow, or Reserve when no copy is free. --%>
                        <a class="btn btn-light" href="${pageContext.request.contextPath}/books?action=view&id=${b.id}">${b.availableCopies > 0 ? '📥 Borrow' : '📌 Reserve'}</a>
                    </c:otherwise>
                </c:choose>
            </div></td>
        </tr>
    </c:forEach>
    <c:if test="${empty books}"><tr><td colspan="8">No books found.</td></tr></c:if>
</table>
</div>
<c:if test="${total > 0}">
<c:url var="base" value="/books"><c:param name="title" value="${title}"/><c:param name="author" value="${author}"/><c:param name="category" value="${category}"/></c:url>
<nav class="pager" aria-label="Pages">
    <span class="muted">${total} book(s) · page ${page} of ${pages}</span>
    <c:if test="${page > 1}"><a class="btn btn-light" href="${base}&page=1">&laquo; First</a><a class="btn btn-light" href="${base}&page=${page - 1}">&lsaquo; Previous</a></c:if>
    <c:if test="${page < pages}"><a class="btn btn-light" href="${base}&page=${page + 1}">Next &rsaquo;</a><a class="btn btn-light" href="${base}&page=${pages}">Last &raquo;</a></c:if>
</nav>
</c:if>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
