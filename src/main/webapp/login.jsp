<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%!
  static String esc(String s){ return s == null ? "" : s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }
%>
<% String ctx = request.getContextPath(); String err = (String) request.getAttribute("error"); %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Login · University Library</title>
  <link rel="stylesheet" href="<%= ctx %>/assets/css/app.css">
</head>
<body class="auth">
  <div class="glass <%= err != null ? "shake" : "" %>">
    <div class="b3d"><div class="b3d-in">
      <div class="f front"><span class="bk">📚</span><b>UniLibrary</b></div>
      <div class="f back"></div><div class="f spine"></div><div class="f pages"></div>
      <div class="f top"></div><div class="f bottom"></div>
    </div></div>
    <h1 style="text-align:center;margin:0 0 6px">UniLibrary</h1>
    <p id="tw" data-type="Sign in to your account|Thousands of stories await|Borrow. Read. Return."></p>
    <% if (request.getParameter("registered") != null) { %><div class="alert ok">Account created. You can log in now.</div><% } %>
    <% if (request.getAttribute("info") != null) { %><div class="alert ok"><%= esc((String) request.getAttribute("info")) %></div><% } %>
    <% if (err != null) { %><div class="alert err"><%= esc(err) %></div><% } %>
    <form method="post" action="<%= ctx %>/login">
      <div class="field"><label>Username</label><input name="username" autofocus required></div>
      <div class="field"><label>Password</label>
        <div class="pw"><input id="pw" type="password" name="password" required>
        <button type="button" data-eye="pw">👁</button></div></div>
      <button class="btn" style="width:100%" type="submit">Log in</button>
    </form>
    <p style="text-align:center;margin:18px 0 0">New here? <a href="<%= ctx %>/register">Create an account</a></p>
  </div>
  <script src="<%= ctx %>/assets/js/app.js"></script>
  <script src="<%= ctx %>/assets/js/fx.js"></script>
</body>
</html>