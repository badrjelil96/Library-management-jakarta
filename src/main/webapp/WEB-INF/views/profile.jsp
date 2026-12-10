<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<% request.setAttribute("pageTitle", "My profile"); request.setAttribute("active", "profile"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="two">
  <div class="card">
    <h3 style="margin-top:0">Account</h3>
    <dl>
      <dt>Name</dt><dd><%= esc(me.getFullName()) %></dd>
      <dt>Username</dt><dd><%= esc(me.getUsername()) %></dd>
      <dt>Email</dt><dd><%= esc(me.getEmail()) %></dd>
      <dt>Role</dt><dd><span class="badge" style="background:#5b4bff"><%= role %></span></dd>
      <dt>Status</dt><dd><%= esc(me.getStatus()) %></dd>
    </dl>
  </div>
  <div class="card">
    <h3 style="margin-top:0">Change password</h3>
    <% if (request.getAttribute("ok") != null) { %><div class="alert ok"><%= request.getAttribute("ok") %></div><% } %>
    <% if (request.getAttribute("err") != null) { %><div class="alert err"><%= request.getAttribute("err") %></div><% } %>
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