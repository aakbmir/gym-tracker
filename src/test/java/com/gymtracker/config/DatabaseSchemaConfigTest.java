package com.gymtracker.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DatabaseSchemaConfigTest {

    @Test
    void acceptsPlainNamesOnly() {
        assertThat(DatabaseSchemaConfig.schema(" gym ")).isEqualTo("gym");
        assertThat(DatabaseSchemaConfig.schema("")).isEmpty();
        assertThat(DatabaseSchemaConfig.schema(null)).isEmpty();
        assertThatThrownBy(() -> DatabaseSchemaConfig.schema("gym; drop table x"))
                .hasMessageContaining("DB_SCHEMA");
    }
}
