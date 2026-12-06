package de.akaflieg_freiburg.enroute.backend.weather.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Parses the time notation of the tiles endpoint: a single full hour, an inclusive range
 * {@code a..b}, or a list {@code a,b,c}. Result is sorted and free of duplicates.
 */
@UtilityClass
public class TimeSelection {

    /** Longer ranges cannot be served anyway; the limit keeps expansion cheap. */
    static final int MAX_HOURS = 1000;

    private static final Pattern TIME = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})T(\\d{2})(?::00(?::00)?)?Z");

    public static List<Instant> parse(String text) {
        int range = text.indexOf("..");
        if (range >= 0) {
            Instant from = parseTime(text.substring(0, range));
            Instant to = parseTime(text.substring(range + 2));
            return expand(from, to);
        }
        var times = new TreeSet<Instant>();
        for (String part : text.split(",", -1)) {
            times.add(parseTime(part));
        }
        if (times.size() > MAX_HOURS) {
            throw new InvalidRequestException("At most " + MAX_HOURS + " times can be requested");
        }
        return List.copyOf(times);
    }

    private static List<Instant> expand(Instant from, Instant to) {
        if (to.isBefore(from)) {
            throw new InvalidRequestException("Range end " + to + " is before its start " + from);
        }
        long hours = Duration.between(from, to).toHours() + 1;
        if (hours > MAX_HOURS) {
            throw new InvalidRequestException("A range can cover at most " + MAX_HOURS + " hours");
        }
        var times = new ArrayList<Instant>((int) hours);
        for (long i = 0; i < hours; i++) {
            times.add(from.plus(Duration.ofHours(i)));
        }
        return times;
    }

    private static Instant parseTime(String text) {
        var matcher = TIME.matcher(text);
        if (!matcher.matches()) {
            throw new InvalidRequestException("Invalid time '" + text + "', expected e.g. 2026-10-25T10Z");
        }
        try {
            return LocalDateTime.parse(matcher.group(1) + "T" + matcher.group(2) + ":00").toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException _) {
            throw new InvalidRequestException("Invalid time '" + text + "'");
        }
    }
}
