# Database

**`library_db.sql`** is the only script: it creates `library_db` with all tables
(`users`, `books`, `borrow_records`, `fines`, `reservations`), their constraints and indexes,
the `admin` account (password chosen at `/setup` on first start) and demo books.

```
mysql -u root < database/library_db.sql
```

The first scripts of modules 2 and 3 (`books.sql`, `borrowing.sql`) were merged into it and
removed; they remain in the Git history. The tables are described in `docs/system-design.md`,
section 4.
