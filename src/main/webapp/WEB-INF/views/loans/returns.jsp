<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Record a return"); request.setAttribute("active", "returns"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>
<c:if test="${not empty flashError}"><div class="alert err"><c:out value="${flashError}"/></div></c:if>

<form method="get" action="${pageContext.request.contextPath}/admin/returns" class="card">
    <label for="q">Search member</label>
    <input id="q" name="q" value="<c:out value='${q}'/>" placeholder="username or name">
    <button type="submit" class="btn btn-light">Search</button>
    <c:if test="${not empty q}"><a class="btn btn-light" href="${pageContext.request.contextPath}/admin/returns">Clear</a></c:if>
</form>

<c:choose>
    <c:when test="${empty loans}">
        <div class="card">No open loans<c:if test="${not empty q}"> for "<c:out value='${q}'/>"</c:if>.</div>
    </c:when>
    <c:otherwise>
        <div class="table-wrap">
        <table>
            <tr><th>Book</th><th>Member</th><th>Borrowed</th><th>Due date</th><th>Status</th><th>Action</th></tr>
            <c:forEach var="r" items="${loans}">
                <tr class="${r.status == 'OVERDUE' ? 'overdue' : ''}">
                    <td><c:out value="${r.book.title}"/></td>
                    <td><c:out value="${r.user.fullName}"/> <span class="muted">(<c:out value="${r.user.username}"/>)</span></td>
                    <td>${r.borrowDateText}</td>
                    <td>${r.dueDateText}</td>
                    <td>
                        <span class="status status-${r.status}">${r.status}</span>
                        <c:if test="${r.status == 'OVERDUE'}"><br><span class="muted">${r.daysLate} day(s) late</span></c:if>
                    </td>
                    <td>
                        <form method="post" action="${pageContext.request.contextPath}/admin/returns" class="inline"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
                            <input type="hidden" name="loanId" value="${r.id}">
                            <input type="hidden" name="q" value="<c:out value='${q}'/>">
                            <button type="submit" class="btn">Return</button>
                        </form>
                    </td>
                </tr>
            </c:forEach>
        </table>
        </div>
    </c:otherwise>
</c:choose>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>

