package com.gymtracker.model;

import java.time.LocalDate;

/** Everything eaten on one day, added up. */
public record DietDayTotal(LocalDate date, int calories, double protein, double carbs, double fat, int foods) {

    /** Eaten as a share of the planned calories, in percent. */
    public int percentOf(int planned) {
        return planned <= 0 ? 0 : (int) Math.round(calories * 100.0 / planned);
    }
}
