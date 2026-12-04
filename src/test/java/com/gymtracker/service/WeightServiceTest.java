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

    private static final LocalDate START = LocalDate.of(2026, 12, 7); // a Monday

    /** One weigh-in per week gaining {@code perWeek} kg/week, with ±0.1 kg noise. */
    private static List<WeighIn> weekly(int readings, double perWeek) {
        List<WeighIn> out = new ArrayList<>();
        for (int i = 0; i < readings; i++) {
            double noise = (i % 2 == 0 ? 1 : -1) * 0.1;
            out.add(new WeighIn(START.plusWeeks(i), 71 + perWeek * i + noise, ""));
        }
        return out;
    }

    private static LocalDate after(List<WeighIn> s) {
        return s.get(s.size() - 1).date().plusDays(1);
    }

    @Test
    void noDataAndCollecting() {
        assertThat(WeightService.analyse(List.of(), 2663, START).status()).isEqualTo(Status.NO_DATA);
        var one = weekly(1, 0.25);
        var r = WeightService.analyse(one, 2663, START.plusDays(2));
        assertThat(r.status()).isEqualTo(Status.COLLECTING);
        assertThat(r.weighedThisWeek()).isTrue();
        assertThat(WeightService.analyse(one, 2663, START.plusDays(8)).weighedThisWeek()).isFalse();
    }

    @Test
    void onTargetUsesTrendLineOfLastFourWeeks() {
        var s = weekly(6, 0.25);
        var r = WeightService.analyse(s, 2663, after(s));
        assertThat(r.status()).isEqualTo(Status.ON_TARGET);
        assertThat(r.ratePerWeek()).isCloseTo(0.25, within(0.08));
        assertThat(r.rateBasis()).contains("trend of your last 5 weigh-ins");
        assertThat(r.points().get(1).change()).isNotNull();
    }

    @Test
    void belowTargetAddsOliveOil() {
        var s = weekly(4, 0.05);
        var r = WeightService.analyse(s, 2663, after(s));
        assertThat(r.status()).isEqualTo(Status.BELOW);
        assertThat(r.advice()).contains("olive oil");
    }

    @Test
    void over05AfterWeekTwoCutsCalories() {
        var s = weekly(4, 0.8);
        var r = WeightService.analyse(s, 2663, after(s));
        assertThat(r.status()).isEqualTo(Status.TOO_FAST);
        assertThat(r.advice()).contains("150 kcal");
        // With only two weigh-ins a fast start is not cut yet.
        var two = weekly(2, 0.8);
        assertThat(WeightService.analyse(two, 2663, after(two)).status()).isEqualTo(Status.SLIGHTLY_FAST);
    }

    @Test
    void noGainOverFourWeeksAt2900IsAMedicalFlag() {
        var s = weekly(5, 0);
        assertThat(WeightService.analyse(s, 2900, after(s)).status()).isEqualTo(Status.MEDICAL);
        assertThat(WeightService.analyse(s, 2663, after(s)).status()).isEqualTo(Status.BELOW);
    }

    @Test
    void projectsGoalDateAndReview() {
        var s = weekly(5, 0.25);
        var r = WeightService.analyse(s, 2663, after(s));
        assertThat(r.projectedGoalDate()).isAfter(LocalDate.of(2027, 5, 1));
        assertThat(r.nextReview()).isEqualTo(START.plusDays(42));
    }
}
