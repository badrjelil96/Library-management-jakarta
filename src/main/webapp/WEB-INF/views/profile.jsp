
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%
    request.setAttribute("pageTitle", "My profile");
    request.setAttribute("active", "profile");
%>
<%@ include file="/WEB-INF/views/_top.jspf" %>

<div class="two">

    <div class="card">
        <h3 style="margin-top:0">Account</h3>

        <dl>
            <dt>Name</dt>
            <dd><%= esc(me.getFullName()) %></dd>

            <dt>Username</dt>
            <dd><%= esc(me.getUsername()) %></dd>

            <dt>Email</dt>
            <dd><%= me.getEmail() == null ? "—" : esc(me.getEmail()) %></dd>

            <dt>Role</dt>
            <dd>
                <span class="badge" style="background:#5b4bff">
                    <%= esc(role) %>
                </span>
            </dd>

            <dt>Status</dt>
            <dd><%= esc(me.getStatus()) %></dd>
        </dl>

        <h3>Edit my details</h3>

        <% if (request.getAttribute("dok") != null) { %>
            <div class="alert ok">
                <%= esc((String) request.getAttribute("dok")) %>
            </div>
        <% } %>

        <% if (request.getAttribute("derr") != null) { %>
            <div class="alert err">
                <%= esc((String) request.getAttribute("derr")) %>
            </div>
        <% } %>

        <form method="post" action="<%= ctx %>/profile">
            <input type="hidden" name="csrf"
                   value="<%= esc((String) session.getAttribute("csrf")) %>">

            <input type="hidden" name="action" value="details">

            <div class="field">
                <label for="fullName">Full name</label>
                <input id="fullName"
                       name="fullName"
                       value="<%= esc(me.getFullName()) %>"
                       required minlength="2" maxlength="100"
                       autocomplete="name">
            </div>

            <div class="field">
                <label for="email">Email (optional)</label>
                <input id="email"
                       type="email"
                       name="email"
                       value="<%= me.getEmail() == null ? "" : esc(me.getEmail()) %>"
                       maxlength="100"
                       autocomplete="email">
            </div>

            <button class="btn" type="submit">Save details</button>
        </form>
    </div>

    <div class="card">
        <h3 style="margin-top:0">Change password</h3>

        <% if (request.getAttribute("ok") != null) { %>
            <div class="alert ok">
                <%= esc((String) request.getAttribute("ok")) %>
            </div>
        <% } %>

        <% if (request.getAttribute("err") != null) { %>
            <div class="alert err">
                <%= esc((String) request.getAttribute("err")) %>
            </div>
        <% } %>

        <form method="post" action="<%= ctx %>/profile">
            <input type="hidden" name="csrf"
                   value="<%= esc((String) session.getAttribute("csrf")) %>">

            <div class="field">
                <label for="old">Current password</label>
                <input id="old"
                       type="password"
                       name="old"
                       required
                       autocomplete="current-password">
            </div>

            <div class="field">
                <label for="np">New password</label>
                <input id="np"
                       type="password"
                       name="np"
                       required minlength="8"
                       autocomplete="new-password">

                <div class="meter">
                    <i id="meter"></i>
                </div>
            </div>

            <div class="field">
                <label for="cf">Confirm new password</label>
                <input id="cf"
                       type="password"
                       name="cf"
                       required minlength="8"
                       autocomplete="new-password">
            </div>

            <button class="btn" type="submit">Update password</button>
        </form>
    </div>

</div>

<script>
(function () {
    const password = document.getElementById("np");
    const meter = document.getElementById("meter");

    if (!password || !meter) return;

    password.addEventListener("input", function () {
        const value = password.value;
        let score = 0;

        if (value.length >= 8) score++;
        if (value.length >= 12) score++;
        if (/[A-Z]/.test(value)) score++;
        if (/[a-z]/.test(value)) score++;
        if (/[0-9]/.test(value)) score++;
        if (/[^A-Za-z0-9]/.test(value)) score++;

        meter.style.width = (score / 6 * 100) + "%";
    });
})();
</script>

<%@ include file="/WEB-INF/views/_bottom.jspf" %>
