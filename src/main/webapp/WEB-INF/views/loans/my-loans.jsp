<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "My loans"); request.setAttribute("active", "my"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<p class="muted">${loans.size()} of ${maxLoans} books borrowed.</p>

<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>
<c:if test="${not empty flashError}"><div class="alert err"><c:out value="${flashError}"/></div></c:if>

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
                                <form method="post" action="${pageContext.request.contextPath}/loans/renew" class="inline"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
                                    <input type="hidden" name="loanId" value="${r.id}">
                                    <button type="submit" class="btn">Renew</button>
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
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>

