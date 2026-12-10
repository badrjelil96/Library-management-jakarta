<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<% request.setAttribute("pageTitle", "My reservations"); request.setAttribute("active", "reservations"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="loans">
<c:if test="${not empty flash}"><div class="alert ok"><c:out value="${flash}"/></div></c:if>
<c:if test="${not empty flashError}"><div class="alert err"><c:out value="${flashError}"/></div></c:if>
<p class="muted">When a reserved book comes back, it is kept for you for ${holdDays} days. When no copy is free, open the book from the Books list and press <b>Reserve</b>.</p>
<c:choose>
    <c:when test="${empty reservations}"><div class="card">You have no reservations. <a href="${pageContext.request.contextPath}/books">Open the Books list</a>.</div></c:when>
    <c:otherwise>
        <div class="table-wrap"><table>
            <tr><th>Book</th><th>Reserved on</th><th>Status</th><th>Action</th></tr>
            <c:forEach var="r" items="${reservations}">
                <tr>
                    <td><c:out value="${r.book.title}"/></td>
                    <td>${r.createdAtText}</td>
                    <td>
                        <span class="status status-RES-${r.status}">${r.status}</span>
                        <c:if test="${r.status == 'WAITING'}"><br><span class="muted">Position in queue: ${positions[r.id]}</span></c:if>
                        <c:if test="${r.status == 'READY'}"><br><span class="muted">Kept for you until ${r.expiresAtText}</span></c:if>
                    </td>
                    <td>
                        <c:if test="${r.status == 'READY'}">
                            <a class="btn" href="${pageContext.request.contextPath}/loans/borrow?bookId=${r.book.id}">Borrow now</a>
                        </c:if>
                        <c:if test="${r.status == 'WAITING' or r.status == 'READY'}">
                            <form method="post" action="${pageContext.request.contextPath}/reservations" class="inline"
                                  onsubmit="return confirm('Cancel this reservation?');"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
                                <input type="hidden" name="action" value="cancel">
                                <input type="hidden" name="id" value="${r.id}">
                                <button type="submit" class="btn btn-light">Cancel</button>
                            </form>
                        </c:if>
                    </td>
                </tr>
            </c:forEach>
        </table></div>
    </c:otherwise>
</c:choose>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
