<%@ page contentType="text/html;charset=UTF-8" %>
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
  <a href="logout">Log out</a>
</body>
</html>