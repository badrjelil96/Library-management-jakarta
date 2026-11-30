<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Borrow – <c:out value="${book.title}"/></title>
</head>
<body>
<%@ include file="_header.jspf" %>
<main>
    <h1>Confirm borrowing</h1>

    <c:if test="${not empty errors}">
        <div class="error"><ul><c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach></ul></div>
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

    <form method="post" action="${pageContext.request.contextPath}/loans/borrow" class="inline">
        <input type="hidden" name="bookId" value="${book.id}">
        <button type="submit" class="btn btn-primary" <c:if test="${not empty errors}">disabled</c:if>>Confirm</button>
    </form>
    <a class="btn" href="${pageContext.request.contextPath}/books?action=view&id=${book.id}">Cancel</a>
</main>
</body>
</html>
