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
    void convertsANeonStyleUrl() {
        Map<String, Object> p = DatabaseUrlEnvironmentPostProcessor.convert(
                "postgresql://neondb_owner:abc123@ep-cool-name-123456-pooler.eu-central-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require");
        assertThat(p.get("spring.datasource.url")).isEqualTo(
                "jdbc:postgresql://ep-cool-name-123456-pooler.eu-central-1.aws.neon.tech/neondb?sslmode=require&channelBinding=require");
        assertThat(p.get("spring.datasource.username")).isEqualTo("neondb_owner");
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
