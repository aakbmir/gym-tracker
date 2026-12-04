package com.gymtracker.web;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Formatting helpers available in templates as ${@fmt.xxx(...)}. */
@Component("fmt")
public class Fmt {
    private static final DateTimeFormatter NICE = DateTimeFormatter.ofPattern("EEE, d MMM yyyy");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM");

    /** 60.0 -> "60", 62.5 -> "62.5" */
    public String num(double v) {
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format("%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    /** +0.25 / -0.10 (two decimals, always signed). */
    public String signed(double v) {
        return (v >= 0 ? "+" : "") + String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    public String date(LocalDate d) { return d == null ? "" : d.format(NICE); }

    public String dayDate(LocalDate d) { return d == null ? "" : d.format(DAY); }

    public String shortDate(LocalDate d) { return d == null ? "" : d.format(SHORT); }

    public String ago(LocalDate d) {
        if (d == null) return "never";
        long days = ChronoUnit.DAYS.between(d, LocalDate.now());
        if (days == 0) return "today";
        if (days == 1) return "yesterday";
        if (days < 0) return "in " + (-days) + " days";
        if (days < 14) return days + " days ago";
        if (days < 60) return (days / 7) + " weeks ago";
        return (days / 30) + " months ago";
    }
}
