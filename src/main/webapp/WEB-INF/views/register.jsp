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
  <title>Create account · University Library</title>
  <link rel="stylesheet" href="<%= ctx %>/assets/css/app.css">
</head>
<body class="auth">
  <div class="glass" style="max-width:440px">
    <h1>Create account</h1>
    <p style="color:#d6dcff;margin:0 0 18px">Join the library as a student</p>
    <% if (err != null) { %><div class="alert err"><%= esc(err) %></div><% } %>
    <form method="post" action="<%= ctx %>/register">
      <input name="website" tabindex="-1" autocomplete="off" style="position:absolute;left:-9999px">
      <div class="field"><label>Full name</label><input name="fullName" value="<%= esc((String) request.getAttribute("fn")) %>" required></div>
      <div class="field"><label>Username</label><input name="username" value="<%= esc((String) request.getAttribute("fu")) %>" required></div>
      <div class="field"><label>Email (optional)</label><input type="email" name="email" value="<%= esc((String) request.getAttribute("fe")) %>"></div>
      <div class="field"><label>Password</label><input id="np" type="password" name="password" minlength="8" required>
        <div class="meter"><i id="meter"></i></div></div>
      <div class="field"><label>Confirm password</label><input type="password" name="confirm" required></div>
      <button class="btn" style="width:100%" type="submit">Sign up</button>
    </form>
    <p style="text-align:center;margin:16px 0 0">Already have an account? <a href="<%= ctx %>/login">Log in</a></p>
  </div>
  <script src="<%= ctx %>/assets/js/app.js"></script>
</body>
</html>