<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${book.title}"/></title>
    <style>
        body { font-family: Arial, sans-serif; margin: 24px; max-width: 520px; }
        dt { font-weight: bold; margin-top: 10px; }
        dd { margin: 0; }
        .btn { padding: 8px 14px; border: 1px solid #888; border-radius: 4px; text-decoration: none; color: #222; }
    </style>
</head>
<body>
<h1><c:out value="${book.title}"/></h1>
<dl>
    <dt>Author</dt><dd><c:out value="${book.author}"/></dd>
    <dt>ISBN</dt><dd><c:out value="${book.isbn}"/></dd>
    <dt>Category</dt><dd><c:out value="${book.category}"/></dd>
    <dt>Total copies</dt><dd>${book.totalCopies}</dd>
    <dt>Available copies</dt><dd>${book.availableCopies}</dd>
    <dt>Borrowed copies</dt><dd>${book.borrowedCopies}</dd>
</dl>
<p>
    <a class="btn" href="${pageContext.request.contextPath}/books">&larr; Back to list</a>
    <%-- Borrow button (Member 3 – Borrow & Return module) --%>
    <c:if test="${sessionScope.currentUser.role == 'STUDENT' or sessionScope.currentUser.role == 'TEACHER'}">
        <c:choose>
            <c:when test="${book.availableCopies > 0}">
                <a class="btn" href="${pageContext.request.contextPath}/loans/borrow?bookId=${book.id}">Borrow this book</a>
            </c:when>
            <c:otherwise><span>No copy available</span></c:otherwise>
        </c:choose>
    </c:if>
</p>
</body>
</html>
