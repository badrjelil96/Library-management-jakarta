package edu.library.entity;

/** Status of a borrow record (see docs/detailed-design/01-business-rules.md, section 7). */
public enum LoanStatus {
    ACTIVE,
    OVERDUE,
    RETURNED,
    RETURNED_LATE;

    /** True while the book is still with the member. */
    public boolean isOpen() {
        return this == ACTIVE || this == OVERDUE;
    }
}
