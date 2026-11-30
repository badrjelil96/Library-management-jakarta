<%@ page contentType="text/html;charset=UTF-8" %>
<%
  if (session.getAttribute("user") == null) {
      response.sendRedirect("login");
      return;
  }
%>
<!DOCTYPE html>
<html>
<head><title>Dashboard</title></head>
<body>
  <h2>Welcome, ${sessionScope.user.fullName}</h2>
  <p>Role: ${sessionScope.user.role}</p>
  <a href="logout">Log out</a>
</body>
</html>