package com.opspilot.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Date helpers. Day boundaries (daily/monthly statistics) use the server's time zone. */
public final class TimeUtil {
    public static final ZoneId ZONE = ZoneId.systemDefault();

    private TimeUtil() { }

    public static Instant startOfDay(LocalDate d) { return d.atStartOfDay(ZONE).toInstant(); }

    /** First instant AFTER the given day (use with "<"). */
    public static Instant endOfDayExclusive(LocalDate d) { return d.plusDays(1).atStartOfDay(ZONE).toInstant(); }

    public static LocalDate toLocalDate(Instant i) { return i.atZone(ZONE).toLocalDate(); }

    public static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 1)) + "…";
    }
}
