<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Fines"); request.setAttribute("active", "fines"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>
<c:if test="${not empty flashError}"><div class="alert err"><c:out value="${flashError}"/></div></c:if>
<form method="get" action="${pageContext.request.contextPath}/admin/fines" class="card">
    <input name="q" value="<c:out value='${q}'/>" placeholder="Member username or name">
    <label class="muted"><input type="checkbox" name="all" value="1" ${all ? 'checked' : ''} style="min-width:0;flex:0"> Show paid fines too</label>
    <button type="submit" class="btn btn-light">Search</button>
</form>
<c:choose>
    <c:when test="${empty fines}"><div class="card">No ${all ? '' : 'unpaid '}fines<c:if test="${not empty q}"> for "<c:out value='${q}'/>"</c:if>.</div></c:when>
    <c:otherwise>
        <div class="table-wrap"><table>
            <tr><th>Member</th><th>Book</th><th>Returned</th><th>Days late</th><th>Amount</th><th>Status</th></tr>
            <c:forEach var="f" items="${fines}">
                <tr>
                    <td><c:out value="${f.user.fullName}"/> <span class="muted">(<c:out value="${f.user.username}"/>)</span></td>
                    <td><c:out value="${f.loan.book.title}"/></td>
                    <td>${f.loan.returnDateText}</td>
                    <td>${f.daysLate}</td>
                    <td><b>${f.amount} RMB</b></td>
                    <td><c:choose>
                        <c:when test="${f.paid}"><span class="status status-RETURNED">PAID</span> <span class="muted">${f.paidAtText}</span></c:when>
                        <c:otherwise>
                            <form method="post" action="${pageContext.request.contextPath}/admin/fines" class="inline"
                                  onsubmit="return confirm('Mark this fine as paid?');"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
                                <input type="hidden" name="fineId" value="${f.id}">
                                <input type="hidden" name="q" value="<c:out value='${q}'/>">
                                <input type="hidden" name="all" value="${all ? '1' : '0'}">
                                <button type="submit" class="btn">Mark paid</button>
                            </form>
                        </c:otherwise>
                    </c:choose></td>
                </tr>
            </c:forEach>
        </table></div>
    </c:otherwise>
</c:choose>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
