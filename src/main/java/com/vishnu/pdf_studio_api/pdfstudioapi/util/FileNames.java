package com.vishnu.pdf_studio_api.pdfstudioapi.util;

/**
 * Normalises user-supplied output file names before they reach a response header or the filesystem.
 *
 * <p>{@code outFileName} arrives from the client on nearly every endpoint and was previously
 * interpolated straight into {@code Content-Disposition}. A name containing a quote, semicolon or
 * newline could truncate or split the header; one containing {@code ../} or a path separator is a
 * traversal risk the moment a tool writes to disk (which the streaming work does). This collapses
 * anything unsafe to a single safe token.
 */
public final class FileNames {

    /** Longest name we emit — comfortably under the 255-byte limit common to most filesystems. */
    private static final int MAX_LENGTH = 120;

    /** Anything outside this set is replaced with '_'. Deliberately conservative. */
    // Letters and digits of any script: a Hindi name such as "रिपोर्ट" used to become all
    // underscores and fall back to a generic name. Quotes, semicolons and control characters —
    // the ones that can break a header — are still replaced.
    private static final String UNSAFE = "[^\\p{L}\\p{M}\\p{N} ._()\\-\\[\\]]";

    /** What counts as a file extension: "pdf", "docx", "mp4" — not the "2026" of "Invoice 12.03.2026". */
    private static final java.util.regex.Pattern EXTENSION = java.util.regex.Pattern.compile("[A-Za-z][A-Za-z0-9]{0,4}");

    private FileNames() {}

    /**
     * Returns a safe base name (no extension, no path), falling back when the input is unusable.
     *
     * @param provided the client-supplied name; may be null/blank
     * @param fallback used when {@code provided} is absent or sanitises to nothing
     */
    public static String safeBaseName(String provided, String fallback) {
        String candidate = sanitize(provided);
        if (!candidate.isEmpty()) return candidate;
        String safeFallback = sanitize(fallback);
        return safeFallback.isEmpty() ? "output" : safeFallback;
    }

    /**
     * Strips the directory portion and extension, removes unsafe characters, and truncates.
     * Returns an empty string when nothing usable remains.
     */
    public static String sanitize(String name) {
        if (name == null || name.isBlank()) return "";

        // Drop any directory component (handles both separators, and Windows-style input).
        String base = name.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);

        base = stripExtension(base);
        base = base.replaceAll(UNSAFE, "_").trim();

        // Collapse runs of separators introduced by the replacement, and trim leading dots so the
        // result can never be a hidden file or a "." / ".." traversal token.
        base = base.replaceAll("_{2,}", "_").replaceAll("^[._]+", "").trim();

        // By code point: cutting at a UTF-16 index can split a surrogate pair into a lone half.
        if (base.codePointCount(0, base.length()) > MAX_LENGTH) {
            base = base.substring(0, base.offsetByCodePoints(0, MAX_LENGTH)).trim();
        }
        return base;
    }

    /** Removes a trailing extension, if present. {@code report.pdf} → {@code report}. */
    public static String stripExtension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || !EXTENSION.matcher(filename.substring(dot + 1)).matches()) return filename;
        return filename.substring(0, dot);
    }
}
