<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Create an account · University Library</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/app.css">
</head>
<body class="auth">
  <div class="glass">
    <h1>📚 Create an account</h1>
    <p class="muted" style="color:#d6dcff;margin:0 0 22px">For students. Teacher accounts are created by the library.</p>
    <c:if test="${not empty errors}">
      <div class="alert err"><c:forEach var="e" items="${errors}"><div><c:out value="${e}"/></div></c:forEach></div>
    </c:if>
    <form method="post" action="${pageContext.request.contextPath}/register">
      <div class="field"><label>Username</label><input name="username" required maxlength="50" value="<c:out value='${param.username}'/>"></div>
      <div class="field"><label>Full name</label><input name="fullName" required maxlength="120" value="<c:out value='${param.fullName}'/>"></div>
      <div class="field"><label>Email</label><input type="email" name="email" maxlength="120" value="<c:out value='${param.email}'/>"></div>
      <div class="field"><label>Password (8+ characters)</label>
        <div class="pw"><input id="pw" type="password" name="password" required minlength="8">
        <button type="button" data-eye="pw">👁</button></div></div>
      <div class="field"><label>Confirm password</label><input type="password" name="confirm" required minlength="8"></div>
      <button class="btn" style="width:100%" type="submit">Create account</button>
    </form>
    <p style="margin:18px 0 0;text-align:center;color:#d6dcff">Already registered? <a href="${pageContext.request.contextPath}/login" style="color:#fff;font-weight:700">Log in</a></p>
  </div>
  <script src="${pageContext.request.contextPath}/assets/js/app.js"></script>
</body>
</html>
