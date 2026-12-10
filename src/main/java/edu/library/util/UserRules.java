package edu.library.util;

import java.util.regex.Pattern;

/** The checks on a member's name and email, shared by registration, the admin page and Profile. */
public final class UserRules {

    public static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.-]{3,30}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private UserRules() { }

    /** Null when the name and email are valid, otherwise the message to show. Email may be empty. */
    public static String checkDetails(String fullName, String email) {
        String n = fullName == null ? "" : fullName.trim(), e = email == null ? "" : email.trim();
        if (n.length() < 2 || n.length() > 100) return "Full name must be 2–100 characters.";
        if (!e.isEmpty() && (e.length() > 100 || !EMAIL.matcher(e).matches())) return "Email is not valid.";
        return null;
    }
}
