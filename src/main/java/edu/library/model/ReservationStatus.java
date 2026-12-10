package edu.library.model;

/** Life of a reservation (Module 4). */
public enum ReservationStatus {
    /** Waiting for a copy to come back. */
    WAITING,
    /** A copy came back and is kept for this member until expires_at (FR-24). */
    READY,
    /** The member borrowed the book. */
    FULFILLED,
    /** Cancelled by the member. */
    CANCELLED,
    /** Not borrowed before expires_at. */
    EXPIRED;

    public boolean isOpen() { return this == WAITING || this == READY; }
}
