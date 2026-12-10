
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Books - University Library</title>
    <style>
        body { font-family: Arial, sans-serif; margin: 24px; color: #222; }
        table { border-collapse: collapse; width: 100%; margin-top: 16px; }
        th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }
        th { background: #f3f3f3; }
        .flash { background: #e7f6ec; padding: 8px 12px; margin: 12px 0; border-radius: 4px; }
        .btn { padding: 6px 12px; border: 1px solid #888; border-radius: 4px; background: #fff;
               cursor: pointer; text-decoration: none; color: #222; font-size: 14px; }
        .btn-primary { background: #2f6fed; color: #fff; border-color: #2f6fed; }
        .btn-danger { background: #d9534f; color: #fff; border-color: #d9534f; }
        form.inline { display: inline; }
        .filters input, .filters select { padding: 6px; margin-right: 6px; }
        .low { color: #c0392b; font-weight: bold; }
        .table-wrap { overflow-x: auto; }
    </style>
</head>
<body>

<h1>Book Catalogue</h1>

<c:if test="${not empty flash}">
    <div class="flash"><c:out value="${flash}"/></div>
</c:if>

<form class="filters" method="get" action="${pageContext.request.contextPath}/books">
    <input type="text" name="title" placeholder="Title" value="<c:out value='${title}'/>">
    <input type="text" name="author" placeholder="Author" value="<c:out value='${author}'/>">

    <select name="category">
        <option value="">All categories</option>
        <c:forEach var="cat" items="${categories}">
            <option value="<c:out value='${cat}'/>"
                ${cat.equalsIgnoreCase(category) ? 'selected' : ''}>
                <c:out value="${cat}"/>
            </option>
        </c:forEach>
    </select>

    <button class="btn btn-primary" type="submit">Search</button>
    <a class="btn" href="${pageContext.request.contextPath}/books">Reset</a>
</form>

<!-- Only Librarians can add books -->
<c:if test="${isLibrarian}">
    <p>
        <a class="btn btn-primary"
           href="${pageContext.request.contextPath}/books?action=new">
            + Add book
        </a>
    </p>
</c:if>

<div class="table-wrap">
<table>
    <thead>
    <tr>
        <th>Title</th>
        <th>Author</th>
        <th>ISBN</th>
        <th>Category</th>
        <th>Total</th>
        <th>Available</th>
        <th>Borrowed</th>

        <!-- Actions column only for Librarians -->
        <c:if test="${isLibrarian}">
            <th>Actions</th>
        </c:if>
    </tr>
    </thead>

    <tbody>
    <c:forEach var="b" items="${books}">
        <tr>
            <td><c:out value="${b.title}"/></td>
            <td><c:out value="${b.author}"/></td>
            <td><c:out value="${b.isbn}"/></td>
            <td><c:out value="${b.category}"/></td>
            <td>${b.totalCopies}</td>
            <td class="${b.availableCopies == 0 ? 'low' : ''}">
                ${b.availableCopies}
            </td>
            <td>${b.borrowedCopies}</td>

            <!-- View, Edit and Delete only for Librarians -->
            <c:if test="${isLibrarian}">
                <td>
                    <a class="btn"
                       href="${pageContext.request.contextPath}/books?action=view&id=${b.id}">
                        View
                    </a>

                    <a class="btn"
                       href="${pageContext.request.contextPath}/books?action=edit&id=${b.id}">
                        Edit
                    </a>

                    <form class="inline"
                          method="post"
                          action="${pageContext.request.contextPath}/books"
                          onsubmit="return confirm('Delete this book?');">

                        <input type="hidden" name="action" value="delete">
                        <input type="hidden" name="id" value="${b.id}">

                        <button class="btn btn-danger" type="submit">
                            Delete
                        </button>
                    </form>
                </td>
            </c:if>
        </tr>
    </c:forEach>

    <c:if test="${empty books}">
        <tr>
            <td colspan="${isLibrarian ? 8 : 7}">No books found.</td>
        </tr>
    </c:if>
    </tbody>
</table>
</div>

</body>
</html>
