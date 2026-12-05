<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%
  if (session.getAttribute("currentUser") == null) {
      response.sendRedirect("login");
      return;
  }
%>
<!DOCTYPE html>
<html>
<head><title>Dashboard</title></head>
<body>
  <h2>Welcome, ${sessionScope.currentUser.fullName}</h2>
  <p>Role: ${sessionScope.currentUser.role}</p>
  <ul>
    <li><a href="books">Book catalog</a></li>
    <c:choose>
      <c:when test="${sessionScope.currentUser.role == 'LIBRARIAN' or sessionScope.currentUser.role == 'ADMIN'}">
        <li><a href="admin/returns">Record a return</a></li>
      </c:when>
      <c:otherwise>
        <li><a href="loans/my">My loans</a></li>
        <li><a href="loans/history">Borrow history</a></li>
      </c:otherwise>
    </c:choose>
  </ul>
  <a href="logout">Log out</a>
</body>
</html>