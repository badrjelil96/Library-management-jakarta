<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Book details"); request.setAttribute("active", "books"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:set var="isStaff" value="${sessionScope.currentUser.role == 'LIBRARIAN' or sessionScope.currentUser.role == 'ADMIN'}"/>
<div class="card" style="max-width:640px">
    <h2 style="margin-top:0"><c:out value="${book.title}"/></h2>
    <dl>
        <dt>Author</dt><dd><c:out value="${book.author}"/></dd>
        <dt>ISBN</dt><dd><c:out value="${book.isbn}"/></dd>
        <dt>Category</dt><dd><c:out value="${book.category}"/></dd>
        <dt>Total copies</dt><dd>${book.totalCopies}</dd>
        <dt>Available</dt><dd>${book.availableCopies}</dd>
        <dt>Borrowed</dt><dd>${book.borrowedCopies}</dd>
    </dl>
    <p style="margin-bottom:0">
        <a class="btn btn-light" href="${pageContext.request.contextPath}/books">&larr; Back to list</a>
        <c:if test="${not isStaff}">
            <c:choose>
                <c:when test="${book.availableCopies > 0}">
                    <a class="btn" href="${pageContext.request.contextPath}/loans/borrow?bookId=${book.id}">Borrow this book</a>
                </c:when>
                <c:otherwise>
                    <form class="inline" method="post" action="${pageContext.request.contextPath}/reservations"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
                        <input type="hidden" name="action" value="reserve">
                        <input type="hidden" name="bookId" value="${book.id}">
                        <button class="btn" type="submit">No copy available – Reserve</button>
                    </form>
                </c:otherwise>
            </c:choose>
        </c:if>
        <c:if test="${isStaff}">
            <a class="btn" href="${pageContext.request.contextPath}/books?action=edit&id=${book.id}">Edit</a>
        </c:if>
    </p>
</div>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
