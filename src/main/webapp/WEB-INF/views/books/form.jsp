<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${empty book.id ? 'Add' : 'Edit'} book</title>
    <style>
        body { font-family: Arial, sans-serif; margin: 24px; max-width: 520px; }
        label { display: block; margin-top: 12px; font-weight: bold; }
        input { width: 100%; padding: 8px; box-sizing: border-box; }
        .errors { background: #fdecea; padding: 8px 12px; border-radius: 4px; }
        .btn { padding: 8px 14px; border: 1px solid #888; border-radius: 4px; background: #fff;
               cursor: pointer; text-decoration: none; color: #222; font-size: 14px; }
        .btn-primary { background: #2f6fed; color: #fff; border-color: #2f6fed; }
    </style>
</head>
<body>
<h1>${empty book.id ? 'Add a book' : 'Edit book'}</h1>

<c:if test="${not empty errors}">
    <div class="errors"><ul><c:forEach var="e" items="${errors}"><li><c:out value="${e}"/></li></c:forEach></ul></div>
</c:if>

<form method="post" action="${pageContext.request.contextPath}/books">
    <input type="hidden" name="action" value="save">
    <input type="hidden" name="id" value="${book.id}">

    <label>Title</label>
    <input type="text" name="title" required maxlength="200" value="<c:out value='${book.title}'/>">

    <label>Author</label>
    <input type="text" name="author" required maxlength="150" value="<c:out value='${book.author}'/>">

    <label>ISBN</label>
    <input type="text" name="isbn" required maxlength="20" value="<c:out value='${book.isbn}'/>">

    <label>Category</label>
    <input type="text" name="category" required maxlength="80" value="<c:out value='${book.category}'/>">

    <label>Total copies</label>
    <input type="number" name="totalCopies" required min="0" value="${book.totalCopies}">

    <p>
        <button class="btn btn-primary" type="submit">Save</button>
        <a class="btn" href="${pageContext.request.contextPath}/books">Cancel</a>
    </p>
</form>
</body>
</html>
