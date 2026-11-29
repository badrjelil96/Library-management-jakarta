<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>My loans – University Library</title>
</head>
<body>
<%@ include file="_header.jspf" %>
<main>
    <h1>My loans</h1>
    <p class="muted">${loans.size()} of ${maxLoans} books borrowed.</p>

    <c:if test="${not empty flash}"><div class="flash"><c:out value="${flash}"/></div></c:if>
    <c:if test="${not empty flashError}"><div class="error"><c:out value="${flashError}"/></div></c:if>

    <c:choose>
        <c:when test="${empty loans}">
            <div class="card">You have no borrowed books. <a href="${pageContext.request.contextPath}/books">Browse the catalog</a>.</div>
        </c:when>
        <c:otherwise>
            <div class="table-wrap">
            <table>
                <tr><th>Book</th><th>Borrowed</th><th>Due date</th><th>Status</th><th>Renewals</th><th>Action</th></tr>
                <c:forEach var="r" items="${loans}">
                    <tr class="${r.status == 'OVERDUE' ? 'overdue' : ''}">
                        <td><c:out value="${r.book.title}"/></td>
                        <td>${r.borrowDateText}</td>
                        <td>${r.dueDateText}</td>
                        <td>
                            <span class="status status-${r.status}">${r.status}</span>
                            <c:if test="${r.status == 'OVERDUE'}"><br><span class="muted">${r.daysLate} day(s) late</span></c:if>
                        </td>
                        <td>${r.renewCount}</td>
                        <td>
                            <c:choose>
                                <c:when test="${renewable[r.id]}">
                                    <form method="post" action="${pageContext.request.contextPath}/loans/renew" class="inline">
                                        <input type="hidden" name="loanId" value="${r.id}">
                                        <button type="submit" class="btn btn-primary">Renew</button>
                                    </form>
                                </c:when>
                                <c:otherwise><span class="muted">–</span></c:otherwise>
                            </c:choose>
                        </td>
                    </tr>
                </c:forEach>
            </table>
            </div>
            <p class="muted">Return books at the library desk. Overdue books cannot be renewed.</p>
        </c:otherwise>
    </c:choose>
</main>
</body>
</html>
