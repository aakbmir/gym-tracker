package com.gymtracker.shared;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

/** Formatting helpers available in templates as ${@fmt.xxx(...)}. */
@Component("fmt")
public class Fmt {
    private static final DateTimeFormatter NICE = DateTimeFormatter.ofPattern("EEE, d MMM yyyy");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM");

    /** 60.0 -> "60", 62.5 -> "62.5" */
    public String num(double value) {
        if (value == Math.rint(value)) return String.valueOf((long) value);
        return String.format("%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    /** +0.25 / -0.10 (two decimals, always signed). */
    public String signed(double value) {
        return (value >= 0 ? "+" : "") + String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    public String date(LocalDate date) {
        return date == null ? "" : date.format(NICE);
    }

    public String dayDate(LocalDate date) {
        return date == null ? "" : date.format(DAY);
    }

    public String shortDate(LocalDate date) {
        return date == null ? "" : date.format(SHORT);
    }

    public String ago(LocalDate date) {
        if (date == null) return "never";
        long days = ChronoUnit.DAYS.between(date, LocalDate.now());
        if (days == 0) return "today";
        if (days == 1) return "yesterday";
        if (days < 0) return "in " + (-days) + " days";
        if (days < 14) return days + " days ago";
        if (days < 60) return (days / 7) + " weeks ago";
        return (days / 30) + " months ago";
    }
}
