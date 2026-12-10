<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "Reports"); request.setAttribute("active", "reports"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<div class="grid" style="margin-top:0">
    <div class="card stat"><div class="ico" style="--c:#5b4bff">🔄</div><div><b>${totals.loansOpen}</b><span class="muted">Open loans (${totals.loansTotal} in total)</span></div></div>
    <div class="card stat"><div class="ico" style="--c:#ef4444">⏰</div><div><b>${overdue.size()}</b><span class="muted">Overdue loans</span></div></div>
    <div class="card stat"><div class="ico" style="--c:#f59e0b">💰</div><div><b>${totals.finesUnpaid} RMB</b><span class="muted">Unpaid fines (${totals.finesPaid} RMB paid)</span></div></div>
    <div class="card stat"><div class="ico" style="--c:#10b981">📌</div><div><b>${totals.reservationsOpen}</b><span class="muted">Open reservations · ${totals.members} active members</span></div></div>
</div>

<h3 class="sec">Monthly borrowing (last 12 months)</h3>
<div class="card">
    <div class="chart">
        <c:forEach var="m" items="${monthly}">
            <div class="col" title="${m.key}: ${m.value[0]} loans, ${m.value[1]} returns">
                <div class="bars">
                    <i class="b1" style="height:${m.value[0] * 100 / monthlyMax}%"></i>
                    <i class="b2" style="height:${m.value[1] * 100 / monthlyMax}%"></i>
                </div>
                <span>${m.key.substring(5)}/${m.key.substring(2,4)}</span>
                <small>${m.value[0]} / ${m.value[1]}</small>
            </div>
        </c:forEach>
    </div>
    <p class="muted" style="margin:8px 0 0"><i class="dot b1"></i> Loans &nbsp; <i class="dot b2"></i> Returns</p>
</div>

<div class="two">
    <div>
        <h3 class="sec" style="margin-top:0">Most borrowed books</h3>
        <div class="table-wrap"><table>
            <tr><th>#</th><th>Book</th><th>Loans</th></tr>
            <c:forEach var="b" items="${topBooks}" varStatus="s">
                <tr><td>${s.index + 1}</td><td><c:out value="${b[0]}"/><br><span class="muted"><c:out value="${b[1]}"/></span></td><td><b>${b[2]}</b></td></tr>
            </c:forEach>
            <c:if test="${empty topBooks}"><tr><td colspan="3">No loans yet.</td></tr></c:if>
        </table></div>
    </div>
    <div>
        <h3 class="sec" style="margin-top:0">Most active members</h3>
        <div class="table-wrap"><table>
            <tr><th>#</th><th>Member</th><th>Loans</th></tr>
            <c:forEach var="u" items="${topMembers}" varStatus="s">
                <tr><td>${s.index + 1}</td><td><c:out value="${u[0]}"/><br><span class="muted"><c:out value="${u[1]}"/> · ${u[2]}</span></td><td><b>${u[3]}</b></td></tr>
            </c:forEach>
            <c:if test="${empty topMembers}"><tr><td colspan="3">No loans yet.</td></tr></c:if>
        </table></div>
    </div>
</div>

<h3 class="sec">Overdue loans</h3>
<div class="table-wrap"><table>
    <tr><th>Book</th><th>Member</th><th>Due date</th><th>Days late</th><th>Fine so far</th></tr>
    <c:forEach var="r" items="${overdue}">
        <tr class="overdue">
            <td><c:out value="${r.book.title}"/></td>
            <td><c:out value="${r.user.fullName}"/> <span class="muted">(<c:out value="${r.user.username}"/>)</span></td>
            <td>${r.dueDateText}</td>
            <td>${r.daysLate}</td>
            <td>${r.daysLate * 10} RMB</td>
        </tr>
    </c:forEach>
    <c:if test="${empty overdue}"><tr><td colspan="5">No overdue loans. 👍</td></tr></c:if>
</table></div>
<p class="muted"><a href="#" onclick="window.print();return false">🖨 Print this report</a></p>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
