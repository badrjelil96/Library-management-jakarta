<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "My fines"); request.setAttribute("active", "fines"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>
<c:if test="${not empty flashError}"><div class="alert err"><c:out value="${flashError}"/></div></c:if>
<div class="card stat">
    <div class="ico" style="--c:${unpaidTotal > 0 ? '#ef4444' : '#10b981'}">💰</div>
    <div><b>${unpaidTotal} RMB</b><span class="muted">Unpaid total · ${perDay} RMB per late day. Pay at the library desk.</span></div>
</div>
<c:if test="${unpaidTotal > 0}">
    <div class="alert err">You cannot borrow or renew books until your fines are paid.</div>
</c:if>
<c:choose>
    <c:when test="${empty fines}"><div class="card">You have no fines. 👍</div></c:when>
    <c:otherwise>
        <div class="table-wrap"><table>
            <tr><th>Book</th><th>Due date</th><th>Returned</th><th>Days late</th><th>Amount</th><th>Status</th></tr>
            <c:forEach var="f" items="${fines}">
                <tr>
                    <td><c:out value="${f.loan.book.title}"/></td>
                    <td>${f.loan.dueDateText}</td>
                    <td>${f.loan.returnDateText}</td>
                    <td>${f.daysLate}</td>
                    <td><b>${f.amount} RMB</b></td>
                    <td><c:choose>
                        <c:when test="${f.paid}"><span class="status status-RETURNED">PAID</span><br><span class="muted">${f.paidAtText}</span></c:when>
                        <c:otherwise><span class="status status-OVERDUE">UNPAID</span></c:otherwise>
                    </c:choose></td>
                </tr>
            </c:forEach>
        </table></div>
    </c:otherwise>
</c:choose>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
