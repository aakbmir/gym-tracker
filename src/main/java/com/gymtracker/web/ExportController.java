package com.gymtracker.web;

import com.gymtracker.storage.ExcelStore;
import com.gymtracker.storage.SheetData;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** "Download backup": every table as a sheet of one Excel workbook. */
@Controller
public class ExportController {

    private final JdbcClient db;
    private final ExcelStore excel;

    public ExportController(JdbcClient db, ExcelStore excel) {
        this.db = db;
        this.excel = excel;
    }

    @GetMapping("/export")
    @Transactional(readOnly = true)
    public void export(HttpServletResponse response) throws IOException {
        List<SheetData> sheets = List.of(
                sheet("Exercises", List.of("ID", "Body Part", "Exercise", "Equipment", "Target Sets", "Target Reps", "Notes"),
                        "select id, body_part, name, equipment, target_sets, target_reps, notes from exercise order by body_part, position, id"),
                sheet("Workout Log", List.of("Date", "Body Part", "Exercise ID", "Exercise", "Set", "Reps", "Weight (kg)", "Notes"),
                        """
                        select s.workout_date, e.body_part, e.id, e.name, s.set_number, s.reps, s.weight, s.notes
                        from set_entry s join exercise e on e.id = s.exercise_id
                        order by s.workout_date, e.body_part, e.position, s.set_number"""),
                sheet("Workout Plans", List.of("Date", "Body Part", "Exercise ID", "Exercise", "Done"),
                        """
                        select p.plan_date, e.body_part, e.id, e.name, case when p.completed then 'yes' else 'no' end
                        from workout_plan p join exercise e on e.id = p.exercise_id order by p.plan_date, p.position"""),
                sheet("Diet Plan", List.of("ID", "Meal", "Food", "Quantity", "Calories (kcal)", "Protein (g)", "Carbs (g)", "Fat (g)"),
                        "select id, meal, food, quantity, calories, protein, carbs, fat from diet_item order by position, id"),
                sheet("Diet Log", List.of("Date", "Plan Item ID", "Meal", "Food", "Calories (kcal)", "Protein (g)", "Carbs (g)", "Fat (g)", "Quantity"),
                        "select log_date, item_id, meal, food, calories, protein, carbs, fat, quantity from diet_log order by log_date, id"),
                sheet("Weigh-ins", List.of("Date", "Weight (kg)", "Notes"),
                        "select weigh_date, weight, notes from weigh_in order by weigh_date"),
                sheet("Leg Day Routines", List.of("ID", "Routine", "Phase", "Item", "Dose", "Notes"),
                        "select id, routine, phase, name, dose, notes from mobility_item order by position, id"),
                sheet("Leg Day Log", List.of("Date", "Item ID", "Routine", "Item"),
                        """
                        select l.log_date, i.id, i.routine, i.name
                        from mobility_log l join mobility_item i on i.id = l.item_id order by l.log_date, i.position"""));

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"gym-tracker-backup-" + LocalDate.now() + ".xlsx\"");
        excel.write(response.getOutputStream(), sheets);
    }

    private SheetData sheet(String name, List<String> headers, String sql) {
        List<List<Object>> rows = db.sql(sql).query((ResultSet rs, int i) -> row(rs, headers.size())).list();
        return new SheetData(name, headers, rows);
    }

    private static List<Object> row(ResultSet rs, int columns) throws SQLException {
        List<Object> values = new ArrayList<>(columns);
        for (int c = 1; c <= columns; c++) {
            Object v = rs.getObject(c);
            if (v instanceof BigDecimal b) v = b.doubleValue();
            else if (v instanceof java.sql.Date d) v = d.toLocalDate().toString();
            else if (v instanceof LocalDate d) v = d.toString();
            values.add(v == null ? "" : v);
        }
        return values;
    }
}
