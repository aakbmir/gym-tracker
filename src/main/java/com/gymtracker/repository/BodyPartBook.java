package com.gymtracker.repository;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.Exercise;
import com.gymtracker.model.SetEntry;

import java.util.List;

/** In-memory copy of one body part's workbook: its exercise library and its workout log. */
public record BodyPartBook(BodyPart part, List<Exercise> exercises, List<SetEntry> log) {
}
