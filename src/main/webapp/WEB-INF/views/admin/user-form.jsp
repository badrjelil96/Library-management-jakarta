<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Member"); request.setAttribute("active", "users"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>
<c:if test="${not empty flashError}"><div class="alert err"><c:out value="${flashError}"/></div></c:if>
<c:if test="${not empty errors}">
    <div class="alert err"><ul><c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach></ul></div>
</c:if>
<div class="two">
<form method="post" action="${pageContext.request.contextPath}/admin/users" class="card form">
    <h3 style="margin-top:0">${empty member ? 'Add a member' : 'Edit member'}</h3>
    <input type="hidden" name="action" value="${empty member ? 'add' : 'update'}">
    <input type="hidden" name="id" value="${member.id}">
    <div class="field"><label>Username</label>
        <c:choose>
            <c:when test="${empty member}"><input name="username" required maxlength="50" value="<c:out value='${param.username}'/>"></c:when>
            <c:otherwise><input value="<c:out value='${member.username}'/>" disabled></c:otherwise>
        </c:choose></div>
    <div class="field"><label>Full name</label><input name="fullName" required maxlength="120"
        value="<c:out value='${not empty param.fullName ? param.fullName : member.fullName}'/>"></div>
    <div class="field"><label>Email</label><input type="email" name="email" maxlength="120"
        value="<c:out value='${not empty param.email ? param.email : member.email}'/>"></div>
    <c:set var="curRole" value="${not empty param.role ? param.role : (empty member ? 'STUDENT' : member.role)}"/>
    <div class="field"><label>Role</label><select name="role">
        <c:forEach var="r" items="${roles}"><option ${r == curRole ? 'selected' : ''}>${r}</option></c:forEach>
    </select></div>
    <c:choose>
        <c:when test="${empty member}">
            <div class="field"><label>Password (8+ characters)</label><input type="password" name="password" required minlength="8"></div>
        </c:when>
        <c:otherwise>
            <div class="field"><label>Status</label><select name="status">
                <option ${member.status == 'ACTIVE' ? 'selected' : ''}>ACTIVE</option>
                <option ${member.status == 'DISABLED' ? 'selected' : ''}>DISABLED</option>
            </select></div>
        </c:otherwise>
    </c:choose>
    <button type="submit" class="btn">Save</button>
    <a class="btn btn-light" href="${pageContext.request.contextPath}/admin/users">Cancel</a>
</form>
<c:if test="${not empty member}">
<form method="post" action="${pageContext.request.contextPath}/admin/users" class="card form">
    <h3 style="margin-top:0">Set a new password</h3>
    <input type="hidden" name="action" value="reset">
    <input type="hidden" name="id" value="${member.id}">
    <div class="field"><label>New password (8+ characters)</label><input type="password" name="password" required minlength="8"></div>
    <button type="submit" class="btn">Change password</button>
</form>
</c:if>
</div>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
