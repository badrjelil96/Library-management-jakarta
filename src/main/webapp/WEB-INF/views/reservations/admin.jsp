<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Reservations"); request.setAttribute("active", "reservations"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>
<c:if test="${not empty flashError}"><div class="alert err"><c:out value="${flashError}"/></div></c:if>
<c:choose>
    <c:when test="${empty reservations}"><div class="card">No open reservations.</div></c:when>
    <c:otherwise>
        <div class="table-wrap"><table>
            <tr><th>Book</th><th>Member</th><th>Reserved on</th><th>Status</th></tr>
            <c:forEach var="r" items="${reservations}">
                <tr>
                    <td><c:out value="${r.book.title}"/> <span class="muted">(${r.book.availableCopies} available)</span></td>
                    <td><c:out value="${r.user.fullName}"/> <span class="muted">(<c:out value="${r.user.username}"/>)</span></td>
                    <td>${r.createdAtText}</td>
                    <td><span class="status status-RES-${r.status}">${r.status}</span>
                        <c:if test="${r.status == 'READY'}"><br><span class="muted">Kept until ${r.expiresAtText}</span></c:if></td>
                </tr>
            </c:forEach>
        </table></div>
    </c:otherwise>
</c:choose>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
