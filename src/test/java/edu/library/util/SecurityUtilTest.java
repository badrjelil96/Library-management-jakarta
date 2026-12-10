package edu.library.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests of passwords (FR-03, NFR-02), account input rules (FR-01, FR-06) and JSON output. No database. */
class SecurityUtilTest {

    @Test
    void passwordIsStoredHashedAndSalted() {
        String h1 = PasswordUtil.hash("correct horse");
        String h2 = PasswordUtil.hash("correct horse");
        assertFalse(h1.contains("correct horse"), "the password itself is never stored");
        assertTrue(h1.contains(":"), "salt:hash");
        assertNotEquals(h1, h2, "a random salt gives a different hash every time");
        assertTrue(PasswordUtil.verify("correct horse", h1));
        assertTrue(PasswordUtil.verify("correct horse", h2));
        assertFalse(PasswordUtil.verify("Correct horse", h1));
        assertFalse(PasswordUtil.verify("", h1));
    }

    @Test
    void unusableStoredValuesNeverMatch() {
        assertFalse(PasswordUtil.verify("CHANGE_ME", "CHANGE_ME"), "the first-run placeholder is not a password");
        assertFalse(PasswordUtil.verify("x", null));
        assertFalse(PasswordUtil.verify("x", ""));
    }

    @Test
    void nameAndEmailRules() {
        assertNull(UserRules.checkDetails("Test Student", ""));
        assertNull(UserRules.checkDetails("Test Student", null));
        assertNull(UserRules.checkDetails("أستاذ", "t1@uni.test"), "Arabic names are allowed");
        assertEquals("Full name must be 2–100 characters.", UserRules.checkDetails("B", ""));
        assertEquals("Full name must be 2–100 characters.", UserRules.checkDetails("x".repeat(101), ""));
        assertEquals("Email is not valid.", UserRules.checkDetails("Bob", "not-an-email"));
        assertEquals("Email is not valid.", UserRules.checkDetails("Bob", "a@b"));
        assertEquals("Email is not valid.", UserRules.checkDetails("Bob", "a b@c.de"));
    }

    @Test
    void usernameRule() {
        assertTrue(UserRules.USERNAME.matcher("student1").matches());
        assertTrue(UserRules.USERNAME.matcher("a.b-c_d").matches());
        assertFalse(UserRules.USERNAME.matcher("ab").matches(), "at least 3 characters");
        assertFalse(UserRules.USERNAME.matcher("x".repeat(31)).matches(), "at most 30 characters");
        assertFalse(UserRules.USERNAME.matcher("bad name").matches());
        assertFalse(UserRules.USERNAME.matcher("<script>").matches());
    }

    @Test
    void jsonStringsAreEscaped() {
        assertEquals("null", Json.q(null));
        assertEquals("\"Clean Code\"", Json.q("Clean Code"));
        assertEquals("\"say \\\"hi\\\" \\\\ ok\"", Json.q("say \"hi\" \\ ok"));
        assertEquals("\"a\\nb\\tc\"", Json.q("a\nb\tc"));
        assertEquals("\"\\u0001\"", Json.q("\u0001"));
    }
}
