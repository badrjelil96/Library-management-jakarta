<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<% request.setAttribute("pageTitle", "Catalogue"); request.setAttribute("active", "catalog");
   request.setAttribute("pageScript", "catalog.js"); %>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="tools card">
  <input id="q" class="search" placeholder="Search by title, author or ISBN…   ( press / )" autocomplete="off">
  <select id="sort" class="sel">
    <option value="title">Title A–Z</option>
    <option value="author">Author A–Z</option>
    <option value="avail">Most available</option>
    <option value="new">Newest first</option>
  </select>
  <label class="chk"><input type="checkbox" id="only"> Available only</label>
  <button class="ibtn" id="view" type="button" title="Grid / list">▦</button>
  <button class="ibtn" id="surprise" type="button">🎲 Surprise me</button>
  <% if (staff) { %><a class="ibtn" href="<%= ctx %>/admin/export">⬇ CSV</a><% } %>
</div>
<div class="pills" id="pills"></div>
<p class="muted" id="count"></p>
<div class="shelf" id="shelf"></div>
<div id="sentinel" style="height:2px"></div>
<div class="empty" id="empty" hidden>😕 No books match your search.<br><br><button class="sbtn" id="clear" type="button">Clear filters</button></div>
<div class="muted" style="text-align:center;padding:18px" id="end"></div>

<div class="modal" id="modal" hidden>
  <div class="mbox">
    <button class="x" id="mx" type="button">✕</button>
    <div id="mcover"></div>
    <div class="mbody">
      <span class="tag" id="mc"></span>
      <h2 id="mt"></h2>
      <div class="muted" id="ma"></div>
      <dl style="margin-top:14px"><dt>ISBN</dt><dd id="mi"></dd><dt>Copies</dt><dd id="mn"></dd></dl>
      <div class="bar"><i id="mb" style="width:0"></i></div>
      <p class="muted" id="ms"></p>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <%-- Set per book by catalog.js: Borrow / Reserve for members, Manage for staff. --%>
        <a class="btn" id="mborrow" href="<%= ctx %>/books">📥 Borrow</a>
        <button class="ibtn" id="mfav" type="button">♡ Favorite</button>
      </div>
      <div class="muted" style="margin-top:16px" id="simt"></div>
      <div class="sim" id="sim"></div>
    </div>
  </div>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>