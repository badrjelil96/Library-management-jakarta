<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Members"); request.setAttribute("active", "users"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>
<c:if test="${not empty flashError}"><div class="alert err"><c:out value="${flashError}"/></div></c:if>
<form method="get" action="${pageContext.request.contextPath}/admin/users" class="card">
    <input name="q" value="<c:out value='${q}'/>" placeholder="Username, name or email">
    <button type="submit" class="btn btn-light">Search</button>
    <a class="btn" href="${pageContext.request.contextPath}/admin/users?action=new">+ Add member</a>
</form>
<div class="table-wrap"><table>
    <tr><th>Name</th><th>Username</th><th>Email</th><th>Role</th><th>Status</th><th></th></tr>
    <c:forEach var="u" items="${users}">
        <tr>
            <td><c:out value="${u.fullName}"/></td>
            <td><c:out value="${u.username}"/></td>
            <td><c:out value="${u.email}"/></td>
            <td><span class="status status-ACTIVE">${u.role}</span></td>
            <td><span class="status ${u.status == 'ACTIVE' ? 'status-RETURNED' : 'status-OVERDUE'}">${u.status}</span></td>
            <td><a class="btn btn-light" href="${pageContext.request.contextPath}/admin/users?action=edit&id=${u.id}">Edit</a></td>
        </tr>
    </c:forEach>
    <c:if test="${empty users}"><tr><td colspan="6">No members found.</td></tr></c:if>
</table></div>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
