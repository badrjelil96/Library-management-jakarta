<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" import="java.util.*" %>
<% request.setAttribute("pageTitle", "User management"); request.setAttribute("active", "users"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<%
  List<Object[]> users = (List<Object[]>) request.getAttribute("users");
  String csrf = (String) request.getAttribute("csrf");
  String fOk = (String) request.getAttribute("flashOk"), fErr = (String) request.getAttribute("flashErr");
  String q = (String) request.getAttribute("q"), rf = (String) request.getAttribute("roleFilter");
  String[] ROLES = {"STUDENT", "TEACHER", "LIBRARIAN", "ADMIN"};
%>
<% if (fOk != null) { %><div class="alert ok"><%= esc(fOk) %></div><% } %>
<% if (fErr != null) { %><div class="alert err"><%= esc(fErr) %></div><% } %>

<details class="card" style="margin-bottom:16px">
  <summary>＋ Add a user</summary>
  <form method="post" action="<%= ctx %>/admin/users">
    <input type="hidden" name="csrf" value="<%= csrf %>"><input type="hidden" name="action" value="create">
    <div class="row">
      <div class="field"><label>Full name</label><input name="fullName" required></div>
      <div class="field"><label>Username</label><input name="username" required></div>
      <div class="field"><label>Email (optional)</label><input type="email" name="email"></div>
      <div class="field"><label>Password (min 8)</label><input type="password" name="password" minlength="8" required></div>
      <div class="field"><label>Role</label>
        <select name="role" class="sel" style="width:100%;padding:12px">
          <% for (String r : ROLES) { %><option><%= r %></option><% } %>
        </select></div>
    </div>
    <button class="btn" type="submit">Create user</button>
  </form>
</details>

<form class="tools card" method="get" action="<%= ctx %>/admin/users">
  <input class="search" name="q" value="<%= esc(q) %>" placeholder="Search name, username or email…">
  <select class="sel" name="role">
    <option value="">All roles</option>
    <% for (String r : ROLES) { %><option <%= r.equals(rf) ? "selected" : "" %>><%= r %></option><% } %>
  </select>
  <button class="btn" type="submit">Search</button>
  <span class="muted"><%= users.size() %> user(s)</span>
</form>

<div class="card scroll" style="margin-top:16px;padding:0">
<table class="tbl">
  <tr><th>User</th><th>Email</th><th>Role</th><th>Status</th><th>Actions</th></tr>
  <% for (Object[] r : users) {
       int id = ((Number) r[0]).intValue();
       String uname = String.valueOf(r[1]), full = String.valueOf(r[2]);
       String mail = r[3] == null ? "—" : String.valueOf(r[3]);
       String rrole = String.valueOf(r[4]);
       boolean on = "ACTIVE".equals(String.valueOf(r[5]));
       boolean self = me.getId() != null && me.getId() == id;
       int hue = Math.abs(uname.hashCode()) % 360;
  %>
  <tr>
    <td><div class="who"><span class="avatar" style="--h:<%= hue %>"><%= esc(full.isEmpty() ? "?" : full.substring(0, 1).toUpperCase()) %></span>
      <div><b><%= esc(full) %></b> <%= self ? "<span class='badge' style='background:#5b4bff'>you</span>" : "" %><div class="muted">@<%= esc(uname) %></div></div></div></td>
    <td><%= esc(mail) %></td>
    <td>
      <% if (self) { %><span class="tag"><%= rrole %></span><% } else { %>
      <form method="post" action="<%= ctx %>/admin/users">
        <input type="hidden" name="csrf" value="<%= csrf %>"><input type="hidden" name="action" value="role"><input type="hidden" name="id" value="<%= id %>">
        <select class="rolesel" name="role" onchange="this.form.submit()">
          <% for (String x : ROLES) { %><option <%= x.equals(rrole) ? "selected" : "" %>><%= x %></option><% } %>
        </select>
      </form><% } %>
    </td>
    <td><span class="pillst <%= on ? "on" : "off" %>"><%= on ? "Active" : "Disabled" %></span></td>
    <td>
      <details class="uedit"><summary class="sbtn">Edit</summary>
        <form method="post" action="<%= ctx %>/admin/users">
          <input type="hidden" name="csrf" value="<%= csrf %>"><input type="hidden" name="action" value="edit"><input type="hidden" name="id" value="<%= id %>">
          <input name="fullName" value="<%= esc(full) %>" required minlength="2" maxlength="100" aria-label="Full name">
          <input type="email" name="email" value="<%= r[3] == null ? "" : esc(mail) %>" maxlength="100" placeholder="Email (optional)" aria-label="Email">
          <button class="sbtn" type="submit">Save</button>
        </form>
      </details>
      <% if (!self) { %>
      <div style="display:flex;gap:6px;flex-wrap:wrap">
        <form method="post" action="<%= ctx %>/admin/users">
          <input type="hidden" name="csrf" value="<%= csrf %>"><input type="hidden" name="action" value="toggle">
          <input type="hidden" name="id" value="<%= id %>"><input type="hidden" name="to" value="<%= on ? "DISABLED" : "ACTIVE" %>">
          <button class="sbtn <%= on ? "danger" : "" %>" type="submit"><%= on ? "Disable" : "Enable" %></button>
        </form>
        <form method="post" action="<%= ctx %>/admin/users" onsubmit="return confirm('Generate a new temporary password for this user?')">
          <input type="hidden" name="csrf" value="<%= csrf %>"><input type="hidden" name="action" value="reset">
          <input type="hidden" name="id" value="<%= id %>"><input type="hidden" name="uname" value="<%= esc(uname) %>">
          <button class="sbtn" type="submit">Reset password</button>
        </form>
      </div><% } else { %><span class="muted">—</span><% } %>
    </td>
  </tr>
  <% } %>
</table>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>