<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Borrow history"); request.setAttribute("active", "history"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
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
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>

