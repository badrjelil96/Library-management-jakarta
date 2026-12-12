
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<% request.setAttribute("pageTitle", "Dashboard"); request.setAttribute("active", "dashboard");
   request.setAttribute("pageScript", "live.js"); %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<%
  long nUsers = (Long) request.getAttribute("nUsers");
  long nTitles = (Long) request.getAttribute("nTitles");
  long nCopies = (Long) request.getAttribute("nCopies");
  long nBorrowed = (Long) request.getAttribute("nBorrowed");
  int pct = (Integer) request.getAttribute("pct");
%>

<div class="hero">
  <h2><%= request.getAttribute("greeting") %>, <%= esc(me.getFullName()) %> 👋</h2>
  <span class="badge"><%= esc(me.getRole()) %></span>
  <span class="chipl"><i class="livedot on" id="livedot"></i>Live · <span id="upd">just now</span></span>
  <p class="quote" id="quote"></p>
</div>

<c:forEach var="r" items="${readyReservations}">
  <div class="alert ok" style="margin-top:18px">
    📌 <b><c:out value="${r.book.title}"/></b> is back and kept for you until ${r.expiresAtText}.
    <a href="<%= ctx %>/loans/borrow?bookId=${r.book.id}"><b>Borrow it now</b></a>
  </div>
</c:forEach>

<c:forEach var="m" items="${reminders}">
  <div class="alert ${m[0]}" style="margin-top:18px">
    <c:out value="${m[1]}"/>
    <a href="<%= ctx %>/loans/my"><b>My loans</b></a>
  </div>
</c:forEach>

<c:if test="${unpaidFines > 0}">
  <div class="alert err" style="margin-top:18px">
    💰 You have ${unpaidFines} RMB of unpaid fines. Pay at the library desk to borrow again.
    <a href="<%= ctx %>/fines"><b>See my fines</b></a>
  </div>
</c:if>

<div class="grid">
  <% if (staff) { %>
  <div class="card stat">
    <div class="ico" style="--c:#5b4bff">👥</div>
    <div><b id="s-users" data-count="<%= nUsers %>">0</b><span class="muted">Members</span></div>
  </div>
  <% } %>

  <div class="card stat">
    <div class="ico" style="--c:#10b981">📖</div>
    <div><b id="s-titles" data-count="<%= nTitles %>">0</b><span class="muted">Book titles</span></div>
  </div>

  <div class="card stat">
    <div class="ico" style="--c:#0ea5e9">📦</div>
    <div><b id="s-copies" data-count="<%= nCopies %>">0</b><span class="muted">Total copies</span></div>
  </div>

  <div class="card stat">
    <div class="ico" style="--c:#f59e0b">🔄</div>
    <div><b id="s-borrowed" data-count="<%= nBorrowed %>">0</b><span class="muted">Borrowed now</span></div>
  </div>
</div>

<div class="two">
  <div class="card" style="text-align:center">
    <h3 style="margin-top:0;text-align:left">Library usage</h3>
    <div class="gauge" id="gauge" style="--p:<%= pct %>">
      <b id="pct"><%= pct %>%</b>
    </div>
    <p class="muted">of all copies are borrowed</p>
  </div>

  <div class="card">
    <h3 style="margin-top:0">Books by category</h3>
    <div id="cats"></div>
  </div>
</div>

<div class="two">
  <div class="card">
    <h3 style="margin-top:0">🔥 Borrowed most right now</h3>
    <div id="hot"><p class="muted">Loading…</p></div>
  </div>

  <div class="card">
    <h3 style="margin-top:0">✨ New arrivals</h3>
    <div id="fresh"><p class="muted">Loading…</p></div>
  </div>
</div>

<h3 class="sec">Quick actions</h3>

<div class="grid">
  <a class="card" href="<%= ctx %>/catalog">
    <div class="ico" style="--c:#5b4bff">🔎</div>
    <h3>Catalogue</h3>
    <span class="muted">Search the whole library</span>
  </a>

  <% if (!staff) { %>
  <a class="card" href="<%= ctx %>/loans/borrow">
    <div class="ico" style="--c:#10b981">📥</div>
    <h3>Borrow</h3>
    <span class="muted">Borrow a book</span>
  </a>

  <a class="card" href="<%= ctx %>/loans/my">
    <div class="ico" style="--c:#f59e0b">📚</div>
    <h3>My loans</h3>
    <span class="muted">Books you have now</span>
  </a>

  <a class="card" href="<%= ctx %>/loans/history">
    <div class="ico" style="--c:#0ea5e9">🕑</div>
    <h3>History</h3>
    <span class="muted">Your past loans</span>
  </a>

  <a class="card" href="<%= ctx %>/reservations">
    <div class="ico" style="--c:#ec4899">📌</div>
    <h3>Reservations</h3>
    <span class="muted">Books you are waiting for</span>
  </a>
  <% } else { %>

  <a class="card" href="<%= ctx %>/admin/returns">
    <div class="ico" style="--c:#ef4444">📤</div>
    <h3>Returns</h3>
    <span class="muted">Register returned books</span>
  </a>

  <a class="card" href="<%= ctx %>/admin/fines">
    <div class="ico" style="--c:#f59e0b">💰</div>
    <h3>Fines</h3>
    <span class="muted">Unpaid fines, mark as paid</span>
  </a>

  <a class="card" href="<%= ctx %>/admin/reports">
    <div class="ico" style="--c:#0ea5e9">📊</div>
    <h3>Reports</h3>
    <span class="muted">Top books, overdue, monthly</span>
  </a>
  <% } %>

  <% if (admin) { %>
  <a class="card" href="<%= ctx %>/admin/users">
    <div class="ico" style="--c:#8b5cf6">👥</div>
    <h3>Users</h3>
    <span class="muted">Manage accounts and roles</span>
  </a>
  <% } %>
</div>

<%@ include file="/WEB-INF/views/_bottom.jspf" %>
