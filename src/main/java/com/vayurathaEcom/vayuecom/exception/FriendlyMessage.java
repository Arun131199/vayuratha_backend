package com.vayurathaEcom.vayuecom.exception;

import java.util.regex.Pattern;

/** Decides whether an exception text is fit for a user to read. Technical text stays in the server log. */
public final class FriendlyMessage {

    public static final String GENERIC = "Something went wrong on our side. Please try again in a moment";
    public static final String BAD_INPUT = "Some details are not valid. Please check and try again";
    public static final String BAD_ROW = "This row has missing or wrong values. Please check it against the template";

    private static final int MAX_LENGTH = 220;

    private static final Pattern TECHNICAL = Pattern.compile(
            "exception|\\b(java|javax|jakarta|org|com|io|net|tools)\\.[a-z]|\\bsql\\b|jdbc|hibernate|constraint|"
                    + "duplicate key|could not (execute|commit|open|extract|initialize|prepare)|transaction|\\bnull\\b|"
                    + "cannot (invoke|be cast|deserialize|construct|parse)|no enum constant|for input string|index \\d+ out of|"
                    + "unexpected (char|token|end)|json|xml|stack ?trace|https?://|\\bi/o error|connection (refused|reset)|"
                    + "unknownhost|\\bhost\\b|timed out|not configured|api[ -]?key|\\$\\{|[{}<>\\[\\]]",
            Pattern.CASE_INSENSITIVE);

    private FriendlyMessage() {}

    public static boolean isSafe(String message) {
        return message != null && !message.isBlank()
                && message.length() <= MAX_LENGTH
                && !TECHNICAL.matcher(message).find();
    }

    public static String of(String message, String fallback) {
        return isSafe(message) ? message : fallback;
    }

    public static String of(Throwable error, String fallback) {
        return of(error == null ? null : error.getMessage(), fallback);
    }
}
