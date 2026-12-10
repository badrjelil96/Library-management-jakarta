<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%!
  static String esc(String s){ return s == null ? "" : s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }
%>
<%
  Object sc = request.getAttribute("jakarta.servlet.error.status_code");
  int code = sc == null ? 500 : (Integer) sc;
  String ctx = request.getContextPath();
  String title = code == 404 ? "Page not found" : code == 403 ? "Access denied" : "Something went wrong";
  String msg = code == 404 ? "The page you are looking for does not exist or was moved."
             : code == 403 ? "You do not have permission to open this page."
             : "An unexpected error occurred. Please try again in a moment.";
  String detail = code == 403 ? (String) request.getAttribute("jakarta.servlet.error.message") : null;
%>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
  <title><%= code %> · University Library</title>
  <link rel="stylesheet" href="<%= ctx %>/assets/css/app.css">
</head>
<body class="auth">
  <div class="glass" style="text-align:center">
    <p class="big"><%= code %></p>
    <h1><%= title %></h1>
    <p style="color:#d6dcff"><%= msg %></p>
    <% if (detail != null && !detail.isBlank()) { %><div class="alert err"><%= esc(detail) %></div><% } %>
    <div style="display:flex;gap:10px;justify-content:center;margin-top:20px">
      <a class="btn" style="width:auto" href="<%= ctx %>/dashboard">🏠 Home</a>
      <button class="ibtn" onclick="history.back()">← Back</button>
    </div>
  </div>
</body>
</html>