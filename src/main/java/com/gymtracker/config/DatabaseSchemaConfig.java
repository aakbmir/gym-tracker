package com.gymtracker.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * DB_SCHEMA (optional): keep the gym tracker's tables in their own schema, e.g. "gym", when the database
 * is shared with another app. Each connection creates the schema if needed and switches to it; Flyway keeps
 * its history there. Without DB_SCHEMA the database's default schema is used.
 */
@Configuration
public class DatabaseSchemaConfig {

    static String schema(String raw) {
        String schemaName = raw == null ? "" : raw.trim();
        if (!schemaName.isEmpty() && !schemaName.matches("[A-Za-z_][A-Za-z0-9_]*"))
            throw new IllegalArgumentException("DB_SCHEMA must be a plain name like gym, got: " + schemaName);
        return schemaName;
    }

    @Bean
    FlywayConfigurationCustomizer schemaForFlyway(@Value("${DB_SCHEMA:}") String raw) {
        String schema = schema(raw);
        return flyway -> {
            if (!schema.isEmpty()) flyway.schemas(schema);
        };
    }

    @Bean
    static BeanPostProcessor schemaForConnections(@Value("${DB_SCHEMA:}") String raw) {
        String schema = schema(raw);
        return new BeanPostProcessor() {
            @Override
            public Object postProcessBeforeInitialization(Object bean, String name) {
                if (bean instanceof HikariDataSource hikari && !schema.isEmpty()) {
                    boolean isH2 =
                            hikari.getJdbcUrl() != null && hikari.getJdbcUrl().startsWith("jdbc:h2:");
                    hikari.setConnectionInitSql("create schema if not exists " + schema + "; "
                            + (isH2 ? "set schema " : "set search_path to ") + schema);
                }
                return bean;
            }
        };
    }
}
