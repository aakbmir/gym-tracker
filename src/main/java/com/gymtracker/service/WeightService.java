package com.gymtracker.service;

import static com.gymtracker.model.WeightGoals.*;

import com.gymtracker.entity.WeighInEntity;
import com.gymtracker.model.WeighIn;
import com.gymtracker.model.WeightReport;
import com.gymtracker.model.WeightReport.Point;
import com.gymtracker.model.WeightReport.Status;
import com.gymtracker.repository.WeighInRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Weekly weigh-ins (table weigh_in): at most one reading per Monday–Sunday week. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WeightService {

    private final WeighInRepository weighIns;

    /** Oldest first. */
    public List<WeighIn> weighIns() {
        return weighIns.findAllByOrderByWeighDateAsc().stream()
                .map(WeighInEntity::toRecord)
                .toList();
    }

    /**
     * Records the weigh-in of the week containing {@code date}, replacing any earlier reading
     * of that same week.
     * @return true if a reading of that week was replaced
     */
    @Transactional
    public boolean log(LocalDate date, double weight, String notes) {
        if (weight < 30 || weight > 250) throw new IllegalArgumentException("Weight must be between 30 and 250 kg");
        LocalDate monday = weekStart(date);
        int replaced = weighIns.deleteBetween(monday, monday.plusDays(6));
        weighIns.save(WeighInEntity.builder()
                .weighDate(date)
                .weight(Math.round(weight * 100) / 100.0)
                .notes(notes == null ? "" : notes.trim())
                .build());
        return replaced > 0;
    }

    @Transactional
    public void delete(LocalDate date) {
        weighIns.deleteBetween(date, date);
    }

    /** @param plannedCalories the diet plan's daily total, used for the "no gain at ~2,900 kcal" check */
    public WeightReport report(int plannedCalories) {
        return analyse(weighIns(), plannedCalories, LocalDate.now());
    }

    public static LocalDate weekStart(LocalDate date) {
        return date.with(DayOfWeek.MONDAY);
    }

    static WeightReport analyse(List<WeighIn> all, int plannedCalories, LocalDate today) {
        boolean weighedThisWeek =
                all.stream().anyMatch(weighIn -> weekStart(weighIn.date()).equals(weekStart(today)));
        if (all.isEmpty()) {
            return new WeightReport(
                    List.of(),
                    null,
                    null,
                    null,
                    null,
                    "",
                    0,
                    null,
                    false,
                    Status.NO_DATA,
                    "Log your first weekly weigh-in",
                    "Weigh in once a week on the same day, first thing in the morning after the toilet, "
                            + "before eating or drinking.",
                    null,
                    null,
                    null);
        }
        List<Point> points = new ArrayList<>();
        for (int index = 0; index < all.size(); index++) {
            WeighIn weighIn = all.get(index);
            Double change = index == 0
                    ? null
                    : round2(weighIn.weight() - all.get(index - 1).weight());
            points.add(new Point(weighIn.date(), weighIn.weight(), change, weighIn.notes()));
        }
        WeighIn first = all.get(0);
        WeighIn last = all.get(all.size() - 1);
        long days = ChronoUnit.DAYS.between(first.date(), last.date());
        boolean early = days < 14;
        LocalDate nextReview = first.date().plusDays(14 * (days / 14 + 1));

        // Rate: straight-line fit through the last 4 weeks of weigh-ins (needs 3+ readings over 2+ weeks);
        // with less data, the change since the latest reading at least a week older.
        List<WeighIn> window = all.stream()
                .filter(weighIn -> !weighIn.date().isBefore(last.date().minusDays(28)))
                .toList();
        long windowDays = ChronoUnit.DAYS.between(window.get(0).date(), last.date());
        Double rate = null;
        String basis = "";
        double current = last.weight();
        if (window.size() >= 3 && windowDays >= 14) {
            double[] fit = fit(window);
            rate = fit[0] * 7;
            current = fit[1] + fit[0] * ChronoUnit.DAYS.between(window.get(0).date(), last.date());
            basis = "trend of your last " + window.size() + " weigh-ins";
        } else {
            WeighIn previous = null;
            for (WeighIn weighIn : all) if (!weighIn.date().isAfter(last.date().minusDays(6))) previous = weighIn;
            if (previous != null) {
                rate = (last.weight() - previous.weight())
                        / (ChronoUnit.DAYS.between(previous.date(), last.date()) / 7.0);
                basis = "change since " + fmt(previous.date());
            }
        }

        Status status;
        String headline;
        String advice;
        if (rate != null && windowDays >= 28 && rate < NO_GAIN_RATE && plannedCalories >= MEDICAL_KCAL) {
            status = Status.MEDICAL;
            headline = "No gain over 4 weeks at ~" + plannedCalories + " kcal";
            advice = "Per your plan this is a medical flag: book the GP tests (coeliac screen, thyroid, "
                    + "full blood count, ferritin, B12, vitamin D, HbA1c).";
        } else if (rate == null) {
            status = Status.COLLECTING;
            headline = "Collecting data: first trend after next week's weigh-in";
            advice = "Weigh in again next week on the same day. The first diet decision is at the 2-week review on "
                    + fmt(first.date().plusDays(14)) + ".";
        } else {
            String rateText = signed(rate) + " kg/week";
            if (rate < RATE_LOW) {
                status = Status.BELOW;
                headline = "Gaining " + rateText + ": below the 0.15–0.35 target";
                advice = early
                        ? "Early trend from only two weigh-ins. If it is still under 0.15 kg/week at the 2-week review, add 10–15 g olive oil to lunch/dinner rice (+90–130 kcal)."
                        : "Add 10–15 g olive oil to your lunch/dinner rice (+90–130 kcal), then review again in 2 weeks.";
            } else if (rate <= RATE_HIGH) {
                status = Status.ON_TARGET;
                headline = "Gaining " + rateText + ": on target";
                advice = "No change. Keep the plan as it is and review again in 2 weeks.";
            } else if (rate <= RATE_CUT || early) {
                status = Status.SLIGHTLY_FAST;
                headline = "Gaining " + rateText + ": above the 0.35 target";
                advice = early
                        ? "Early weeks often jump from extra food and water in the gut and glycogen. No change yet; judge at the 2-week review."
                        : "Your rules only cut above 0.5 kg/week, so no change. Watch it at the next review.";
            } else {
                status = Status.TOO_FAST;
                headline = "Gaining " + rateText + ": too fast";
                advice =
                        "Remove ~150 kcal per day, mostly from fat (e.g. trim nuts or peanut butter), then review in 2 weeks.";
            }
        }

        double goalMid = (GOAL_LOW + GOAL_HIGH) / 2;
        Double kgToGoal = Math.max(0, GOAL_LOW - last.weight());
        LocalDate projectedGoal = null;
        Double projectedMilestone = null;
        if (rate != null && rate > 0.01) {
            projectedGoal = last.date().plusDays(Math.round(Math.max(0, goalMid - current) / rate * 7));
            long toMilestone = ChronoUnit.DAYS.between(last.date(), MILESTONE_DATE);
            if (toMilestone > 0) projectedMilestone = current + rate * toMilestone / 7.0;
        }
        return new WeightReport(
                points,
                last.weight(),
                last.date(),
                first.weight(),
                rate,
                basis,
                days,
                nextReview,
                weighedThisWeek,
                status,
                headline,
                advice,
                kgToGoal,
                projectedGoal,
                projectedMilestone);
    }

    /** Least-squares line through the readings: returns {slope per day, intercept at the first date}. */
    private static double[] fit(List<WeighIn> readings) {
        LocalDate firstDate = readings.get(0).date();
        int count = readings.size();
        double sumX = 0, sumY = 0, sumXX = 0, sumXY = 0;
        for (WeighIn weighIn : readings) {
            double daysFromStart = ChronoUnit.DAYS.between(firstDate, weighIn.date());
            sumX += daysFromStart;
            sumY += weighIn.weight();
            sumXX += daysFromStart * daysFromStart;
            sumXY += daysFromStart * weighIn.weight();
        }
        double slope = (count * sumXY - sumX * sumY) / (count * sumXX - sumX * sumX);
        return new double[] {slope, (sumY - slope * sumX) / count};
    }

    private static double round2(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private static String signed(double value) {
        return (value >= 0 ? "+" : "") + String.format(Locale.ROOT, "%.2f", value);
    }

    private static String fmt(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("d MMM"));
    }
}
