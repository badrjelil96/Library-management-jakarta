<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Borrow history – University Library</title>
</head>
<body>
<%@ include file="_header.jspf" %>
<main>
    <h1>Borrow history</h1>
    <c:choose>
        <c:when test="${empty loans}">
            <div class="card">No returned books yet.</div>
        </c:when>
        <c:otherwise>
            <div class="table-wrap">
            <table>
                <tr><th>Book</th><th>Borrowed</th><th>Due date</th><th>Returned</th><th>Status</th></tr>
                <c:forEach var="r" items="${loans}">
                    <tr>
                        <td><c:out value="${r.book.title}"/></td>
                        <td>${r.borrowDateText}</td>
                        <td>${r.dueDateText}</td>
                        <td>${r.returnDateText}</td>
                        <td>
                            <span class="status status-${r.status}">${r.status}</span>
                            <c:if test="${r.status == 'RETURNED_LATE'}"><br><span class="muted">${r.daysLate} day(s) late</span></c:if>
                        </td>
                    </tr>
                </c:forEach>
            </table>
            </div>
        </c:otherwise>
    </c:choose>
</main>
</body>
</html>
