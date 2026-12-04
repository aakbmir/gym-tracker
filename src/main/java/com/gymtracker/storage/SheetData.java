package com.gymtracker.storage;

import java.util.List;

/** A sheet to write: header row plus data rows. Number values become numeric cells. */
public record SheetData(String name, List<String> headers, List<List<Object>> rows) {
}
