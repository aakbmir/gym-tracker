package com.gymtracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.gymtracker.model.WeighIn;
import com.gymtracker.model.WeightReport.Status;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class WeightServiceTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 7); // a Monday

    /** One weigh-in per week gaining {@code perWeek} kg/week, with ±0.1 kg noise. */
    private static List<WeighIn> weekly(int readings, double perWeek) {
        List<WeighIn> out = new ArrayList<>();
        for (int week = 0; week < readings; week++) {
            double noise = (week % 2 == 0 ? 1 : -1) * 0.1;
            out.add(new WeighIn(START.plusWeeks(week), 71 + perWeek * week + noise, ""));
        }
        return out;
    }

    private static LocalDate after(List<WeighIn> readings) {
        return readings.get(readings.size() - 1).date().plusDays(1);
    }

    @Test
    void noDataAndCollecting() {
        assertThat(WeightService.analyse(List.of(), 2663, START).status()).isEqualTo(Status.NO_DATA);
        var one = weekly(1, 0.25);
        var report = WeightService.analyse(one, 2663, START.plusDays(2));
        assertThat(report.status()).isEqualTo(Status.COLLECTING);
        assertThat(report.weighedThisWeek()).isTrue();
        assertThat(WeightService.analyse(one, 2663, START.plusDays(8)).weighedThisWeek())
                .isFalse();
    }

    @Test
    void onTargetUsesTrendLineOfLastFourWeeks() {
        var readings = weekly(6, 0.25);
        var report = WeightService.analyse(readings, 2663, after(readings));
        assertThat(report.status()).isEqualTo(Status.ON_TARGET);
        assertThat(report.ratePerWeek()).isCloseTo(0.25, within(0.08));
        assertThat(report.rateBasis()).contains("trend of your last 5 weigh-ins");
        assertThat(report.points().get(1).change()).isNotNull();
    }

    @Test
    void belowTargetAddsOliveOil() {
        var readings = weekly(4, 0.05);
        var report = WeightService.analyse(readings, 2663, after(readings));
        assertThat(report.status()).isEqualTo(Status.BELOW);
        assertThat(report.advice()).contains("olive oil");
    }

    @Test
    void over05AfterWeekTwoCutsCalories() {
        var readings = weekly(4, 0.8);
        var report = WeightService.analyse(readings, 2663, after(readings));
        assertThat(report.status()).isEqualTo(Status.TOO_FAST);
        assertThat(report.advice()).contains("150 kcal");
        // With only two weigh-ins a fast start is not cut yet.
        var two = weekly(2, 0.8);
        assertThat(WeightService.analyse(two, 2663, after(two)).status()).isEqualTo(Status.SLIGHTLY_FAST);
    }

    @Test
    void noGainOverFourWeeksAt2900IsAMedicalFlag() {
        var readings = weekly(5, 0);
        assertThat(WeightService.analyse(readings, 2900, after(readings)).status())
                .isEqualTo(Status.MEDICAL);
        assertThat(WeightService.analyse(readings, 2663, after(readings)).status())
                .isEqualTo(Status.BELOW);
    }

    @Test
    void projectsGoalDateAndReview() {
        var readings = weekly(5, 0.25);
        var report = WeightService.analyse(readings, 2663, after(readings));
        assertThat(report.projectedGoalDate()).isAfter(LocalDate.of(2027, 5, 1));
        assertThat(report.nextReview()).isEqualTo(START.plusDays(42));
    }
}
