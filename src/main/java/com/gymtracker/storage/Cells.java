package com.gymtracker.storage;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Lenient conversions from the string cells returned by {@link ExcelStore#read}. */
public final class Cells {
    private Cells() {}

    public static String str(List<String> row, int i) {
        return i < row.size() && row.get(i) != null ? row.get(i).trim() : "";
    }

    public static int integer(List<String> row, int i) {
        return (int) Math.round(decimal(row, i));
    }

    public static double decimal(List<String> row, int i) {
        String v = str(row, i).replace(",", "");
        if (v.isEmpty()) return 0;
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static LocalDate date(List<String> row, int i) {
        try {
            return LocalDate.parse(str(row, i));
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
