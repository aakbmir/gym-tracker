package com.gymtracker.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DietServiceTest {

    @Test
    void mealTimesSortByTheirStart() {
        assertEquals(5 * 60 + 50, DietService.startMinutes("5:50 – 6:30 am"));
        assertEquals(10 * 60 + 30, DietService.startMinutes("10:30 – 11:00 am"));
        assertEquals(13 * 60, DietService.startMinutes("1:00 – 2:00 pm"));
        assertEquals(19 * 60, DietService.startMinutes("7:00 – 9:00 pm"));
        assertEquals(11 * 60, DietService.startMinutes("11:00 – 1:00 pm"));
        assertEquals(12 * 60 + 30, DietService.startMinutes("12:30 – 1:30 pm"));
        assertEquals(11 * 60 + 30, DietService.startMinutes("11:30 am – 12:30 pm"));
        assertEquals(18 * 60 + 30, DietService.startMinutes("18:30"));
        assertEquals(7 * 60, DietService.startMinutes("7am"));
    }

    @Test
    void mealsWithoutATimeGoLast() {
        assertEquals(Integer.MAX_VALUE, DietService.startMinutes(""));
        assertEquals(Integer.MAX_VALUE, DietService.startMinutes(null));
        assertEquals(Integer.MAX_VALUE, DietService.startMinutes("anytime"));
    }
}
