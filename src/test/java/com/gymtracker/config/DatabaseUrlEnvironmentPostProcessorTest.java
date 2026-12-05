package com.gymtracker.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseUrlEnvironmentPostProcessorTest {

    @Test
    void convertsAPostgresUrlIntoJdbcSettings() {
        Map<String, Object> p = DatabaseUrlEnvironmentPostProcessor.convert(
                "postgres://fly-user:p%40ss%2Fw0rd@pgbouncer.abc123.flympg.net:5432/fly-db?sslmode=require");
        assertThat(p.get("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://pgbouncer.abc123.flympg.net:5432/fly-db?sslmode=require");
        assertThat(p.get("spring.datasource.username")).isEqualTo("fly-user");
        assertThat(p.get("spring.datasource.password")).isEqualTo("p@ss/w0rd");
    }

    @Test
    void handlesMissingPortAndDatabase() {
        Map<String, Object> p = DatabaseUrlEnvironmentPostProcessor.convert("postgresql://u:pw@db.internal");
        assertThat(p.get("spring.datasource.url")).isEqualTo("jdbc:postgresql://db.internal/postgres");
        assertThat(p.get("spring.datasource.password")).isEqualTo("pw");
    }

    @Test
    void passesJdbcUrlsThroughAndRejectsOthers() {
        assertThat(DatabaseUrlEnvironmentPostProcessor.convert("jdbc:postgresql://h/db").get("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://h/db");
        assertThatThrownBy(() -> DatabaseUrlEnvironmentPostProcessor.convert("mysql://h/db"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
