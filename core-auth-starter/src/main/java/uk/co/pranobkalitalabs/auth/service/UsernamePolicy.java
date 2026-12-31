package uk.co.pranobkalitalabs.auth.service;

import java.util.Locale;
import java.util.regex.Pattern;

/** Username rules shared by validation annotations and the service layer. */
public final class UsernamePolicy {

    /** 3–30 characters: letters, digits, underscore and dot. Never contains {@code @}, so it can't look like an email. */
    public static final String REGEX = "^[A-Za-z0-9_.]{3,30}$";
    public static final String MESSAGE = "must be 3-30 characters: letters, digits, '_' or '.'";

    private static final Pattern PATTERN = Pattern.compile(REGEX);

    private UsernamePolicy() {
    }

    public static boolean isValid(String username) {
        return username != null && PATTERN.matcher(username.trim()).matches();
    }

    /** Lower-cases an email address for storage and lookup. */
    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Returns a trimmed string or {@code null} if blank. */
    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
