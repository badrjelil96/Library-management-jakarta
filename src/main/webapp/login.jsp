<%@ page contentType="text/html;charset=UTF-8" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Login - University Library</title>
  <link rel="stylesheet" href="<%= request.getContextPath() %>/assets/css/app.css">
</head>
<body class="auth">
  <div class="auth-card">
    <h1>📚 University Library</h1>
    <p class="sub">Sign in to continue</p>
    <% if (request.getAttribute("error") != null) { %>
      <div class="error">${error}</div>
    <% } %>
    <form method="post" action="<%= request.getContextPath() %>/login">
      <div class="field">
        <label for="username">Username</label>
        <input id="username" name="username" autofocus required>
      </div>
      <div class="field">
        <label for="password">Password</label>
        <input id="password" type="password" name="password" required>
      </div>
      <button class="btn" type="submit">Log in</button>
    </form>
  </div>
</body>
</html>