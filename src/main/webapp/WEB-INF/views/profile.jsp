<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<% request.setAttribute("pageTitle", "My profile"); request.setAttribute("active", "profile"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="two">
  <div class="card">
    <h3 style="margin-top:0">Account</h3>
    <dl>
      <dt>Name</dt><dd><%= esc(me.getFullName()) %></dd>
      <dt>Username</dt><dd><%= esc(me.getUsername()) %></dd>
      <dt>Email</dt><dd><%= me.getEmail() == null ? "—" : esc(me.getEmail()) %></dd>
      <dt>Role</dt><dd><span class="badge" style="background:#5b4bff"><%= role %></span></dd>
      <dt>Status</dt><dd><%= esc(me.getStatus()) %></dd>
    </dl>
    <h3>Edit my details</h3>
    <% if (request.getAttribute("dok") != null) { %><div class="alert ok"><%= esc((String) request.getAttribute("dok")) %></div><% } %>
    <% if (request.getAttribute("derr") != null) { %><div class="alert err"><%= esc((String) request.getAttribute("derr")) %></div><% } %>
    <form method="post" action="<%= ctx %>/profile"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
      <input type="hidden" name="action" value="details">
      <div class="field"><label>Full name</label><input name="fullName" value="<%= esc(me.getFullName()) %>" required minlength="2" maxlength="100"></div>
      <div class="field"><label>Email (optional)</label><input type="email" name="email" value="<%= me.getEmail() == null ? "" : esc(me.getEmail()) %>" maxlength="100"></div>
      <button class="btn" type="submit">Save details</button>
    </form>
  </div>
  <div class="card">
    <h3 style="margin-top:0">Change password</h3>
    <% if (request.getAttribute("ok") != null) { %><div class="alert ok"><%= esc((String) request.getAttribute("ok")) %></div><% } %>
    <% if (request.getAttribute("err") != null) { %><div class="alert err"><%= esc((String) request.getAttribute("err")) %></div><% } %>
    <form method="post" action="<%= ctx %>/profile"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
      <div class="field"><label>Current password</label><input type="password" name="old" required></div>
      <div class="field"><label>New password</label><input id="np" type="password" name="np" required minlength="8">
        <div class="meter"><i id="meter"></i></div></div>
      <div class="field"><label>Confirm new password</label><input type="password" name="cf" required></div>
      <button class="btn" type="submit">Update password</button>
    </form>
  </div>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>