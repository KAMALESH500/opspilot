package com.opspilot.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Hashing helpers used by duplicate alert detection. */
public final class HashUtil {

    /** Words that carry no meaning for deciding whether two alerts describe the same problem. */
    private static final Set<String> STOP_WORDS = new HashSet<>(Set.of(
            "the", "a", "an", "is", "are", "was", "were", "to", "of", "on", "in", "at", "for", "and", "or", "has", "have", "been", "with"));

    private HashUtil() { }

    /**
     * Lower-cases the text, removes digits/punctuation, drops stop words and sorts the distinct words.
     * "Payment API is unavailable!" and "payment api unavailable" therefore produce the same output.
     */
    public static String normalize(String text) {
        if (text == null) return "";
        String cleaned = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").trim();
        Set<String> tokens = new TreeSet<>();            // TreeSet = unique + sorted
        for (String word : cleaned.split("\\s+")) {
            if (!word.isEmpty() && !STOP_WORDS.contains(word)) tokens.add(word);
        }
        return String.join(" ", tokens);
    }

    /** SHA-256 fingerprint of service + category + normalized description (64 hex characters). */
    public static String fingerprint(String serviceName, String category, String description) {
        String key = (serviceName == null ? "" : serviceName.trim().toLowerCase(Locale.ROOT))
                + "|" + (category == null ? "" : category)
                + "|" + normalize(description);
        return sha256(key);
    }

    public static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
