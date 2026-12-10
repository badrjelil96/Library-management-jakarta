# Team decisions

## D-01 Fine rule (2026-12-10)
- 10 RMB per overdue day, no maximum (Requirements Document, FR-21).
- Fines can be marked paid by LIBRARIAN and ADMIN.
- The alternative (1 MAD/day, cap 50 MAD) came from an earlier detailed-design draft and is not used.
- Status: **final** (team decision, 10/12/2026). The fine stays 10 RMB per overdue day, as
  in the Requirements Document. To change it later: `FineService.FINE_PER_DAY` (and a cap in
  `FineService.amountFor` if one is wanted), the fine test cases and the documents.