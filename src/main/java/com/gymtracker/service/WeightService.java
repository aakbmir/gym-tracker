package com.gymtracker.service;

import com.gymtracker.model.WeighIn;
import com.gymtracker.model.WeightReport;
import com.gymtracker.model.WeightReport.Point;
import com.gymtracker.model.WeightReport.Status;
import com.gymtracker.repository.WeightRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.gymtracker.model.WeightGoals.*;

@Service
public class WeightService {

    private final WeightRepository repo;

    public WeightService(WeightRepository repo) {
        this.repo = repo;
    }

    public synchronized List<WeighIn> weighIns() {
        return repo.load();
    }

    /** Records (or replaces) the weigh-in of a day. */
    public synchronized void log(LocalDate date, double weight, String notes) {
        if (weight < 30 || weight > 250) throw new IllegalArgumentException("Weight must be between 30 and 250 kg");
        List<WeighIn> all = new ArrayList<>(repo.load());
        all.removeIf(w -> w.date().equals(date));
        all.add(new WeighIn(date, Math.round(weight * 100) / 100.0, notes == null ? "" : notes.trim()));
        repo.save(all);
    }

    public synchronized void delete(LocalDate date) {
        List<WeighIn> all = new ArrayList<>(repo.load());
        all.removeIf(w -> w.date().equals(date));
        repo.save(all);
    }

    /** @param plannedCalories today's diet-plan total, used for the "no gain at ~2,900 kcal" check */
    public synchronized WeightReport report(int plannedCalories) {
        return analyse(repo.load(), plannedCalories);
    }

    static WeightReport analyse(List<WeighIn> all, int plannedCalories) {
        if (all.isEmpty()) {
            return new WeightReport(List.of(), null, null, null, "", 0, null, Status.NO_DATA,
                    "Start logging your morning weight",
                    "Weigh in every morning after the toilet, before eating or drinking. "
                            + "The trend uses a 7-day average, so single days don't matter.",
                    null, null, null);
        }
        List<Point> points = all.stream()
                .map(w -> new Point(w.date(), w.weight(), avg7(all, w.date()), w.notes()))
                .toList();
        WeighIn first = all.get(0);
        WeighIn last = all.get(all.size() - 1);
        long days = ChronoUnit.DAYS.between(first.date(), last.date());
        double current = avg7(all, last.date());
        double start = avg7(all, first.date().plusDays(6));
        LocalDate nextReview = first.date().plusDays(14 * (days / 14 + 1));

        // Rate: 7-day average now vs 14 days ago; before 2 weeks of data, vs the first week.
        Double rate = null;
        String basis = "";
        Double then14 = avgIfData(all, last.date().minusDays(14));
        if (then14 != null) {
            rate = (current - then14) / 2.0;
            basis = "last 2 weeks";
        } else if (days >= 7) {
            rate = (current - start) / ((days - 6) / 7.0 + 0.0001);
            basis = "since your first week";
        }
        Double then28 = avgIfData(all, last.date().minusDays(28));
        Double rate4w = then28 == null ? null : (current - then28) / 4.0;

        Status status;
        String headline;
        String advice;
        if (rate4w != null && rate4w < NO_GAIN_RATE && plannedCalories >= MEDICAL_KCAL) {
            status = Status.MEDICAL;
            headline = "No gain over 4 weeks at ~" + plannedCalories + " kcal";
            advice = "Per your plan this is a medical flag: book the GP tests (coeliac screen, thyroid, "
                    + "full blood count, ferritin, B12, vitamin D, HbA1c).";
        } else if (rate == null) {
            status = Status.COLLECTING;
            headline = "Collecting data: first trend after 7 days";
            advice = "Keep weighing in daily. The first diet decision is at the 2-week review on "
                    + fmt(first.date().plusDays(14)) + ".";
        } else {
            boolean early = days < 14;
            String rateText = signed(rate) + " kg/week";
            if (rate < RATE_LOW) {
                status = Status.BELOW;
                headline = "Gaining " + rateText + ": below the 0.15–0.35 target";
                advice = early
                        ? "Early trend only. If it is still under 0.15 kg/week at the 2-week review, add 10–15 g olive oil to lunch/dinner rice (+90–130 kcal)."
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
                advice = "Remove ~150 kcal per day, mostly from fat (e.g. trim nuts or peanut butter), then review in 2 weeks.";
            }
        }

        double goalMid = (GOAL_LOW + GOAL_HIGH) / 2;
        Double kgToGoal = Math.max(0, GOAL_LOW - current);
        LocalDate projectedGoal = null;
        Double projectedMilestone = null;
        if (rate != null && rate > 0.01) {
            projectedGoal = last.date().plusDays(Math.round(Math.max(0, goalMid - current) / rate * 7));
            long toMilestone = ChronoUnit.DAYS.between(last.date(), MILESTONE_DATE);
            if (toMilestone > 0) projectedMilestone = current + rate * toMilestone / 7.0;
        }
        return new WeightReport(points, current, start, rate, basis, days, nextReview, status, headline, advice,
                kgToGoal, projectedGoal, projectedMilestone);
    }

    /** Average of the weigh-ins in the 7 days ending on {@code end}; falls back to the latest one before. */
    static double avg7(List<WeighIn> all, LocalDate end) {
        Double a = avgIfData(all, end);
        if (a != null) return a;
        return all.stream().filter(w -> !w.date().isAfter(end)).reduce((x, y) -> y)
                .map(WeighIn::weight).orElse(all.get(0).weight());
    }

    private static Double avgIfData(List<WeighIn> all, LocalDate end) {
        LocalDate from = end.minusDays(6);
        var window = all.stream().filter(w -> !w.date().isBefore(from) && !w.date().isAfter(end))
                .mapToDouble(WeighIn::weight).toArray();
        if (window.length == 0) return null;
        double sum = 0;
        for (double v : window) sum += v;
        return sum / window.length;
    }

    private static String signed(double v) {
        return (v >= 0 ? "+" : "") + String.format(Locale.ROOT, "%.2f", v);
    }

    private static String fmt(LocalDate d) {
        return d.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"));
    }
}
