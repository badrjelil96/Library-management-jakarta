<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<% String ctx = request.getContextPath(); boolean bad = request.getAttribute("error") != null; %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Login · University Library</title>
  <link rel="stylesheet" href="<%= ctx %>/assets/css/app.css">
</head>
<body class="auth">
  <div class="glass <%= bad ? "shake" : "" %>">
    <h1>📚 UniLibrary</h1>
    <p class="muted" style="color:#d6dcff;margin:0 0 22px">Sign in to your account</p>
    <% if (bad) { %><div class="alert err">Wrong username or password</div><% } %>
    <% if (request.getAttribute("info") != null) { %><div class="alert ok"><%= request.getAttribute("info") %></div><% } %>
    <form method="post" action="<%= ctx %>/login">
      <div class="field"><label>Username</label><input name="username" autofocus required></div>
      <div class="field"><label>Password</label>
        <div class="pw"><input id="pw" type="password" name="password" required>
        <button type="button" data-eye="pw">👁</button></div></div>
      <button class="btn" style="width:100%" type="submit">Log in</button>
    </form>
    <p style="margin:18px 0 0;text-align:center;color:#d6dcff">New student? <a href="<%= ctx %>/register" style="color:#fff;font-weight:700">Create an account</a></p>
  </div>
  <script src="<%= ctx %>/assets/js/app.js"></script>
</body>
</html>