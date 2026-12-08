<%@ page contentType="text/html;charset=UTF-8" %>
<%
  edu.library.model.User u = (edu.library.model.User) session.getAttribute("currentUser");
  if (u == null) { response.sendRedirect("login"); return; }
  String role = u.getRole();
  boolean staff = "ADMIN".equals(role) || "LIBRARIAN".equals(role);
  String ctx = request.getContextPath();
%>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Dashboard - University Library</title>
  <link rel="stylesheet" href="<%= ctx %>/assets/css/app.css">
</head>
<body>
  <div class="topbar">
    <strong>📚 University Library</strong>
    <a href="<%= ctx %>/logout">Log out</a>
  </div>
  <div class="container">
    <div class="welcome">
      <h2>Welcome, ${sessionScope.currentUser.fullName}</h2>
      <span class="badge"><%= role %></span>
    </div>
    <div class="grid">
      <a class="card" style="--c:#4f46e5" href="<%= ctx %>/books">
        <div class="icon">📖</div><h3>Books</h3><p>Browse and search the catalogue</p>
      </a>
      <% if (!staff) { %>
      <a class="card" style="--c:#059669" href="<%= ctx %>/loans/borrow">
        <div class="icon">📥</div><h3>Borrow</h3><p>Borrow a book</p>
      </a>
      <a class="card" style="--c:#d97706" href="<%= ctx %>/loans/my">
        <div class="icon">📚</div><h3>My loans</h3><p>Books you have now</p>
      </a>
      <a class="card" style="--c:#0284c7" href="<%= ctx %>/loans/history">
        <div class="icon">🕑</div><h3>History</h3><p>Your past loans</p>
      </a>
      <% } else { %>
      <a class="card" style="--c:#e11d48" href="<%= ctx %>/admin/returns">
        <div class="icon">📤</div><h3>Returns</h3><p>Staff: register returned books</p>
      </a>
      <% } %>
    </div>
  </div>
</body>
</html>