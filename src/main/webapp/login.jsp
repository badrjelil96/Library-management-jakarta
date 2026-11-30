<%@ page contentType="text/html;charset=UTF-8" %>
<!DOCTYPE html>
<html>
<head><title>Login</title></head>
<body>
  <h2>Library Login</h2>
  <p style="color:red">${error}</p>
  <form method="post" action="login">
    <p>Username: <input name="username"></p>
    <p>Password: <input type="password" name="password"></p>
    <button type="submit">Log in</button>
  </form>
</body>
</html>