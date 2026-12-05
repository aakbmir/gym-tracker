package com.gymtracker.seed;

import java.sql.Connection;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * One-time move of all data from another database (e.g. the local H2 file) into the database
 * this app is configured to use. Runs only when {@code GYMTRACKER_COPY_FROM} is set.
 *
 * <p>The source is first brought up to the current schema version, then every table is copied with
 * its ids, and the id counters of the target are moved past the copied rows. The target's gym-tracker rows
 * are replaced; if it already holds logged sets, ticks or weigh-ins the copy refuses unless
 * {@code GYMTRACKER_COPY_REPLACE=true}. Delete this class once your data has moved.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DataCopy implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataCopy.class);

    /** Parents before children, so foreign keys are satisfied while inserting. */
    static final List<String> TABLES =
            List.of("exercise", "set_entry", "workout_plan", "diet_item", "diet_log", "weigh_in");
    /** Tables holding what you logged, as opposed to the starter library and plan. */
    static final List<String> LOGS = List.of("set_entry", "workout_plan", "diet_log", "weigh_in");

    private final DataSource target;
    private final TransactionTemplate transactions;
    private final String from, fromUser, fromPassword;
    private final boolean replace;

    public DataCopy(
            DataSource target,
            TransactionTemplate transactions,
            @Value("${GYMTRACKER_COPY_FROM:${gymtracker.copy-from:}}") String from,
            @Value("${gymtracker.copy-from-username:sa}") String fromUser,
            @Value("${gymtracker.copy-from-password:}") String fromPassword,
            @Value("${GYMTRACKER_COPY_REPLACE:${gymtracker.copy-replace:false}}") boolean replace) {
        this.target = target;
        this.transactions = transactions;
        this.from = from;
        this.fromUser = fromUser;
        this.fromPassword = fromPassword;
        this.replace = replace;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (from == null || from.isBlank()) return;
        DataSource source = new DriverManagerDataSource(from, fromUser, fromPassword);
        Flyway.configure()
                .dataSource(source)
                .locations("classpath:db/migration")
                .load()
                .migrate();
        copy(source, target);
    }

    public void copy(DataSource source, DataSource target) {
        JdbcTemplate sourceDb = new JdbcTemplate(source), targetDb = new JdbcTemplate(target);
        transactions.executeWithoutResult(status -> {
            // The starter library and diet plan (V5) may be replaced; logged history only on request.
            int logged = LOGS.stream().mapToInt(table -> count(targetDb, table)).sum();
            if (logged > 0 && !replace)
                throw new IllegalStateException(
                        "Copy refused: the target database already has " + logged
                                + " logged sets, ticks or weigh-ins. Set GYMTRACKER_COPY_REPLACE=true to delete them and copy anyway.");
            List<String> reversed = new ArrayList<>(TABLES);
            Collections.reverse(reversed);
            reversed.forEach(table -> targetDb.update("delete from " + table));
            for (String table : TABLES) {
                List<Map<String, Object>> rows = sourceDb.queryForList("select * from " + table + " order by id");
                if (!rows.isEmpty()) {
                    List<String> columnNames = columns(sourceDb, table);
                    String sql = "insert into " + table + " (" + String.join(", ", columnNames) + ") values ("
                            + String.join(", ", Collections.nCopies(columnNames.size(), "?")) + ")";
                    targetDb.batchUpdate(
                            sql,
                            rows.stream()
                                    .map(row ->
                                            columnNames.stream().map(row::get).toArray())
                                    .toList());
                }
                resetIdCounter(targetDb, table);
                log.info("Copied {} rows into {}", rows.size(), table);
            }
        });
        log.info("Data copy finished. Remove GYMTRACKER_COPY_FROM so it does not run again.");
    }

    private static int count(JdbcTemplate database, String table) {
        Integer rowCount = database.queryForObject("select count(*) from " + table, Integer.class);
        return rowCount == null ? 0 : rowCount;
    }

    private static List<String> columns(JdbcTemplate database, String table) {
        return database.query("select * from " + table + " where 1 = 0", resultSet -> {
            ResultSetMetaData metaData = resultSet.getMetaData();
            List<String> columnNames = new ArrayList<>();
            for (int columnIndex = 1; columnIndex <= metaData.getColumnCount(); columnIndex++)
                columnNames.add(metaData.getColumnLabel(columnIndex).toLowerCase());
            return columnNames;
        });
    }

    /** So that new rows get ids above the copied ones. */
    private static void resetIdCounter(JdbcTemplate database, String table) {
        Integer max = database.queryForObject("select coalesce(max(id), 0) from " + table, Integer.class);
        int next = (max == null ? 0 : max) + 1;
        String product = database.execute(
                (Connection connection) -> connection.getMetaData().getDatabaseProductName());
        if ("PostgreSQL".equalsIgnoreCase(product)) {
            database.queryForObject(
                    "select setval(pg_get_serial_sequence('" + table + "', 'id'), ?, false)", Long.class, next);
        } else {
            database.execute("alter table " + table + " alter column id restart with " + next);
        }
    }
}
