package com.gymtracker.seed;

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

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * One-time move of all data from another database (e.g. the local H2 file) into the database
 * this app is configured to use. Runs only when {@code gymtracker.copy-from} (env
 * {@code GYMTRACKER_COPY_FROM}) is set, before the starter data is seeded.
 *
 * <p>The source is first brought up to the current schema version, then every table is copied with
 * its ids, and the id counters of the target are moved past the copied rows. The target must be empty,
 * unless {@code gymtracker.copy-replace=true}, which first deletes the target's gym-tracker rows.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DataCopy implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataCopy.class);

    /** Parents before children, so foreign keys are satisfied while inserting. */
    static final List<String> TABLES = List.of("exercise", "set_entry", "workout_plan", "diet_item", "diet_log", "weigh_in");

    private final DataSource target;
    private final TransactionTemplate tx;
    private final String from, fromUser, fromPassword;
    private final boolean replace;

    public DataCopy(DataSource target, TransactionTemplate tx,
                    @Value("${GYMTRACKER_COPY_FROM:${gymtracker.copy-from:}}") String from,
                    @Value("${gymtracker.copy-from-username:sa}") String fromUser,
                    @Value("${gymtracker.copy-from-password:}") String fromPassword,
                    @Value("${GYMTRACKER_COPY_REPLACE:${gymtracker.copy-replace:false}}") boolean replace) {
        this.target = target;
        this.tx = tx;
        this.from = from;
        this.fromUser = fromUser;
        this.fromPassword = fromPassword;
        this.replace = replace;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (from == null || from.isBlank()) return;
        DataSource source = new DriverManagerDataSource(from, fromUser, fromPassword);
        Flyway.configure().dataSource(source).locations("classpath:db/migration").load().migrate();
        copy(source, target);
    }

    public void copy(DataSource source, DataSource target) {
        JdbcTemplate src = new JdbcTemplate(source), dst = new JdbcTemplate(target);
        tx.executeWithoutResult(status -> {
            int existing = TABLES.stream().mapToInt(t -> count(dst, t)).sum();
            if (existing > 0) {
                if (!replace) throw new IllegalStateException("Copy refused: the target database already has "
                        + existing + " gym-tracker rows. Set GYMTRACKER_COPY_REPLACE=true to delete them and copy anyway.");
                List<String> reversed = new ArrayList<>(TABLES);
                Collections.reverse(reversed);
                reversed.forEach(t -> dst.update("delete from " + t));
            }
            for (String table : TABLES) {
                List<Map<String, Object>> rows = src.queryForList("select * from " + table + " order by id");
                if (!rows.isEmpty()) {
                    List<String> cols = columns(src, table);
                    String sql = "insert into " + table + " (" + String.join(", ", cols) + ") values ("
                            + String.join(", ", Collections.nCopies(cols.size(), "?")) + ")";
                    dst.batchUpdate(sql, rows.stream().map(r -> cols.stream().map(r::get).toArray()).toList());
                }
                resetIdCounter(dst, table);
                log.info("Copied {} rows into {}", rows.size(), table);
            }
        });
        log.info("Data copy finished. Remove GYMTRACKER_COPY_FROM so it does not run again.");
    }

    private static int count(JdbcTemplate db, String table) {
        Integer n = db.queryForObject("select count(*) from " + table, Integer.class);
        return n == null ? 0 : n;
    }

    private static List<String> columns(JdbcTemplate db, String table) {
        return db.query("select * from " + table + " where 1 = 0", rs -> {
            ResultSetMetaData md = rs.getMetaData();
            List<String> cols = new ArrayList<>();
            for (int i = 1; i <= md.getColumnCount(); i++) cols.add(md.getColumnLabel(i).toLowerCase());
            return cols;
        });
    }

    /** So that new rows get ids above the copied ones. */
    private static void resetIdCounter(JdbcTemplate db, String table) {
        Integer max = db.queryForObject("select coalesce(max(id), 0) from " + table, Integer.class);
        int next = (max == null ? 0 : max) + 1;
        String product = db.execute((Connection c) -> c.getMetaData().getDatabaseProductName());
        if ("PostgreSQL".equalsIgnoreCase(product)) {
            db.queryForObject("select setval(pg_get_serial_sequence('" + table + "', 'id'), ?, false)", Long.class, next);
        } else {
            db.execute("alter table " + table + " alter column id restart with " + next);
        }
    }
}
