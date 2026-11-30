# Coding Standards

## Package structure

```
edu.library
├── entity    JPA classes (User, Book, BorrowRecord, Fine, Reservation)
├── dao       database access (BookDao, FineDao ...)
├── service   business logic (FineService, BorrowService ...)
├── servlet   web controllers (FineServlet ...)
└── util      shared helpers (JPAUtil ...)
```

JSP pages go in `src/main/webapp/WEB-INF/views/<module>/`

## Naming

- Classes: PascalCase (`BorrowRecord`)
- Methods and variables: camelCase (`calculateFine`)
- Constants: UPPER_SNAKE_CASE (`FINE_PER_DAY`)
- Database tables and columns: snake_case (`borrow_records`, `due_date`)
- Servlets end with  `Servlet`, services with `Service`, DAOs with `Dao`

## Comments

- Javadoc on every public method in service and dao classes
- Comment the "why", not the obvious "what"

## Git rules

- One branch per member, never push directly to `main`
- Pull from `main` before you start working each day
- Small commits with clear messages, e.g. "Add book search by title"
- Open a Pull Request when a feature works; the leader reviews and merges

## Other

- Java 21, UTF-8, 4 spaces for indentation
- No passwords or secrets in the code or on GitHub