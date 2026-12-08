<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>First start · University Library</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/app.css">
</head>
<body class="auth">
  <div class="glass">
    <h1>📚 First start</h1>
    <p class="muted" style="color:#d6dcff;margin:0 0 22px">Choose the password of the <b>admin</b> account. This page closes after it is saved.</p>
    <c:if test="${not empty errors}">
      <div class="alert err"><c:forEach var="e" items="${errors}"><div><c:out value="${e}"/></div></c:forEach></div>
    </c:if>
    <form method="post" action="${pageContext.request.contextPath}/setup">
      <div class="field"><label>Admin password (8+ characters)</label>
        <div class="pw"><input id="pw" type="password" name="password" required minlength="8">
        <button type="button" data-eye="pw">👁</button></div></div>
      <div class="field"><label>Confirm password</label><input type="password" name="confirm" required minlength="8"></div>
      <button class="btn" style="width:100%" type="submit">Save</button>
    </form>
  </div>
  <script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
