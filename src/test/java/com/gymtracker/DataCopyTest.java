package com.gymtracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gymtracker.seed.DataCopy;
import java.time.LocalDate;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

class DataCopyTest {

    private static DataSource db(String name) {
        DataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + name + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();
        return dataSource;
    }

    private static DataCopy copier(DataSource target, boolean replace) {
        return new DataCopy(
                target, new TransactionTemplate(new DataSourceTransactionManager(target)), "unused", "sa", "", replace);
    }

    @Test
    void copiesEveryTableWithItsIdsAndNewIdsContinueAfterThem() {
        DataSource source = db("copy-src"), target = db("copy-dst");
        JdbcTemplate src = new JdbcTemplate(source), dst = new JdbcTemplate(target);
        // Both start with the V5 starter library; the target's copy is simply replaced.
        assertThat(dst.queryForObject("select count(*) from exercise", Integer.class))
                .isGreaterThan(100);
        src.update("delete from diet_item");
        src.update("delete from exercise");
        src.update("insert into exercise (id, body_part, name, position) values (7, 'CHEST', 'Bench', 1)");
        src.update(
                "insert into set_entry (exercise_id, workout_date, set_number, reps, weight) values (7, ?, 1, 8, 60)",
                LocalDate.of(2026, 12, 1));
        src.update(
                "insert into workout_plan (plan_date, exercise_id, position, completed) values (?, 7, 1, true)",
                LocalDate.of(2026, 12, 1));
        src.update("insert into diet_item (id, meal, food, calories) values (3, 'Lunch', 'Rice', 500)");
        src.update(
                "insert into diet_log (log_date, item_id, component, meal, food, quantity, calories) values (?, 3, 0, 'Lunch', 'Rice', '200 g', 260)",
                LocalDate.of(2026, 12, 1));
        src.update("insert into weigh_in (weigh_date, weight) values (?, 71.4)", LocalDate.of(2026, 11, 30));

        copier(target, false).copy(source, target);

        for (String table : new String[] {"exercise", "set_entry", "workout_plan", "diet_item", "diet_log", "weigh_in"})
            assertThat(dst.queryForObject("select count(*) from " + table, Integer.class))
                    .as(table)
                    .isEqualTo(1);
        assertThat(dst.queryForObject("select name from exercise where id = 7", String.class))
                .isEqualTo("Bench");
        assertThat(dst.queryForObject("select quantity from diet_log", String.class))
                .isEqualTo("200 g");
        dst.update("insert into exercise (body_part, name) values ('BACK', 'Row')");
        assertThat(dst.queryForObject("select id from exercise where name = 'Row'", Integer.class))
                .isEqualTo(8);

        // Once the target holds logged data, a second run is refused unless replacing is asked for.
        assertThatThrownBy(() -> copier(target, false).copy(source, target)).hasMessageContaining("COPY_REPLACE");
        copier(target, true).copy(source, target);
        assertThat(dst.queryForObject("select count(*) from exercise", Integer.class))
                .isEqualTo(1);
    }
}
