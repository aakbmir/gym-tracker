package com.gymtracker.model;

import java.time.LocalDate;

/** One morning body-weight reading ("Weigh-ins" sheet). */
public record WeighIn(LocalDate date, double weight, String notes) {
}
