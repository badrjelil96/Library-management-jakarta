<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Confirm borrowing"); request.setAttribute("active", "borrow"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty errors}">
    <div class="alert err"><ul><c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach></ul></div>
</c:if>

<div class="card">
    <dl>
        <dt>Book</dt><dd><c:out value="${book.title}"/></dd>
        <dt>Author</dt><dd><c:out value="${book.author}"/></dd>
        <dt>Copies</dt><dd>${book.availableCopies} available / ${book.totalCopies} total</dd>
        <dt>Borrowed on</dt><dd>${today}</dd>
        <dt>Due date</dt><dd><strong>${dueDate}</strong> (${loanDays} days)</dd>
        <dt>Your loans</dt><dd>${openLoans} of ${maxLoans} books borrowed</dd>
    </dl>
</div>

<form method="post" action="${pageContext.request.contextPath}/loans/borrow" class="inline"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
    <input type="hidden" name="bookId" value="${book.id}">
    <button type="submit" class="btn" <c:if test="${not empty errors}">disabled</c:if>>Confirm</button>
</form>
<a class="btn btn-light" href="${pageContext.request.contextPath}/books?action=view&id=${book.id}">Cancel</a>
<c:if test="${book.availableCopies <= 0}">
<form method="post" action="${pageContext.request.contextPath}/reservations" class="inline"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
    <input type="hidden" name="action" value="reserve">
    <input type="hidden" name="bookId" value="${book.id}">
    <button type="submit" class="btn">Reserve this book</button>
</form>
</c:if>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>

