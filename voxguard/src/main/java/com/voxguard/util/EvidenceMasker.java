package com.voxguard.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Masks synthetic identifier digit sequences in audit evidence snippets and bounds length.
 */
public final class EvidenceMasker {

    private static final Pattern SSN_PATTERN = Pattern.compile("\\b\\d{3}-\\d{2}-(\\d{4})\\b");
    private static final Pattern LONG_DIGITS_PATTERN = Pattern.compile("(?<!\\d)(\\d{2,})(\\d{4})(?!\\d)");

    private EvidenceMasker() {
    }

    public static String sanitizeEvidence(String matchedText, int maxLength) {
        if (matchedText == null) {
            return "";
        }
        String normalized = matchedText.replaceAll("\\s+", " ").trim();
        String masked = maskIdentifiers(normalized);
        if (maxLength > 3 && masked.length() > maxLength) {
            return masked.substring(0, maxLength - 3) + "...";
        }
        if (maxLength > 0 && masked.length() > maxLength) {
            return masked.substring(0, maxLength);
        }
        return masked;
    }

    public static String maskIdentifiers(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String step1 = SSN_PATTERN.matcher(text).replaceAll("***-**-$1");
        Matcher matcher = LONG_DIGITS_PATTERN.matcher(step1);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String prefix = matcher.group(1);
            String lastFour = matcher.group(2);
            String replacement = "*".repeat(prefix.length()) + lastFour;
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
