package com.gymtracker.service;

import com.gymtracker.model.WeighIn;
import com.gymtracker.model.WeightReport.Status;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WeightServiceTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 7);

    /** Daily weigh-ins gaining {@code perWeek} kg/week, with ±0.3 kg day-to-day noise. */
    private static List<WeighIn> series(int days, double perWeek) {
        List<WeighIn> out = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            double noise = (i % 3 - 1) * 0.3;
            out.add(new WeighIn(START.plusDays(i), 71 + perWeek * i / 7.0 + noise, ""));
        }
        return out;
    }

    @Test
    void noDataAndCollecting() {
        assertThat(WeightService.analyse(List.of(), 2663).status()).isEqualTo(Status.NO_DATA);
        assertThat(WeightService.analyse(series(4, 0.25), 2663).status()).isEqualTo(Status.COLLECTING);
    }

    @Test
    void onTargetMeasuresRateOverTwoWeeks() {
        var r = WeightService.analyse(series(28, 0.25), 2663);
        assertThat(r.status()).isEqualTo(Status.ON_TARGET);
        assertThat(r.ratePerWeek()).isCloseTo(0.25, within(0.05));
        assertThat(r.rateBasis()).isEqualTo("last 2 weeks");
    }

    @Test
    void belowTargetAddsOliveOil() {
        var r = WeightService.analyse(series(21, 0.05), 2663);
        assertThat(r.status()).isEqualTo(Status.BELOW);
        assertThat(r.advice()).contains("olive oil");
    }

    @Test
    void over05AfterWeekTwoCutsCalories() {
        var r = WeightService.analyse(series(21, 0.8), 2663);
        assertThat(r.status()).isEqualTo(Status.TOO_FAST);
        assertThat(r.advice()).contains("150 kcal");
        // In the first two weeks a fast start is not cut yet.
        assertThat(WeightService.analyse(series(10, 0.8), 2663).status()).isEqualTo(Status.SLIGHTLY_FAST);
    }

    @Test
    void noGainOverFourWeeksAt2900IsAMedicalFlag() {
        assertThat(WeightService.analyse(series(35, 0), 2900).status()).isEqualTo(Status.MEDICAL);
        // Same flat weight at the current 2,663 kcal plan is just "below target".
        assertThat(WeightService.analyse(series(35, 0), 2663).status()).isEqualTo(Status.BELOW);
    }

    @Test
    void projectsGoalDate() {
        var r = WeightService.analyse(series(28, 0.25), 2663);
        assertThat(r.projectedGoalDate()).isAfter(LocalDate.of(2027, 5, 1));
        assertThat(r.nextReview()).isEqualTo(START.plusDays(28));
    }
}
