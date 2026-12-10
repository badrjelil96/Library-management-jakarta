<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", (request.getAttribute("book") != null && ((edu.library.model.Book) request.getAttribute("book")).getId() != null) ? "Edit book" : "Add a book"); request.setAttribute("active", "books"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty errors}">
    <div class="alert err"><ul><c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach></ul></div>
</c:if>
<form method="post" action="${pageContext.request.contextPath}/books" class="card form" style="max-width:560px"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
    <input type="hidden" name="action" value="save">
    <input type="hidden" name="id" value="${book.id}">
    <div class="field"><label>Title</label><input type="text" name="title" required maxlength="200" value="<c:out value='${book.title}'/>"></div>
    <div class="field"><label>Author</label><input type="text" name="author" required maxlength="150" value="<c:out value='${book.author}'/>"></div>
    <div class="field"><label>ISBN</label><input type="text" name="isbn" required maxlength="20" value="<c:out value='${book.isbn}'/>"></div>
    <div class="field"><label>Category</label><input type="text" name="category" required maxlength="80" value="<c:out value='${book.category}'/>"></div>
    <div class="field"><label>Total copies</label><input type="number" name="totalCopies" required min="0" max="1000" step="1" value="${book.totalCopies}"></div>
    <button class="btn" type="submit">Save</button>
    <a class="btn btn-light" href="${pageContext.request.contextPath}/books">Cancel</a>
</form>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
