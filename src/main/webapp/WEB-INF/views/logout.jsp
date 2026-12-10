<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<% request.setAttribute("pageTitle", "Log out"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="card" style="max-width:420px">
  <h3 style="margin-top:0">Log out?</h3>
  <p class="muted">You are logged in as <b><%= esc(me.getFullName()) %></b>.</p>
  <form method="post" action="<%= ctx %>/logout"><input type="hidden" name="csrf" value="${sessionScope.csrf}">
    <button class="btn" type="submit">🚪 Log out</button>
    <a class="btn btn-light" href="<%= ctx %>/dashboard">Cancel</a>
  </form>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
