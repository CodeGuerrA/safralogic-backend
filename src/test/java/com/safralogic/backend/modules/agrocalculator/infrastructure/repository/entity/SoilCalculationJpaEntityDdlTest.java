package com.safralogic.backend.modules.agrocalculator.infrastructure.repository.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.spi.DelayedDropRegistryNotAvailableImpl;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Guarda o bug que travou o CALC-01: com @Enumerated(STRING) o Hibernate 6
 * gera CHECK (method IN (...)) e o ddl-auto=update nunca recria a constraint,
 * então todo método novo no enum passava a violar o banco existente. A DDL é
 * gerada offline para script, com o dialeto do PostgreSQL, sem conexão.
 */
class SoilCalculationJpaEntityDdlTest {

    @Test
    void ddl_methodColumn_naoGeraCheckComListaDeMetodos(@TempDir Path tempDir) throws IOException {
        Path script = tempDir.resolve("soil_calculations.sql");
        Map<String, Object> settings = Map.of(
                "hibernate.dialect", "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect",
                "hibernate.boot.allow_jdbc_metadata_access", "false",
                "jakarta.persistence.schema-generation.scripts.action", "create",
                "jakarta.persistence.schema-generation.scripts.create-target", script.toString());

        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySettings(settings)
                .build();
        try {
            Metadata metadata = new MetadataSources(registry)
                    .addAnnotatedClass(SoilCalculationJpaEntity.class)
                    .buildMetadata();
            SchemaManagementToolCoordinator.process(
                    metadata, registry, settings, DelayedDropRegistryNotAvailableImpl.INSTANCE);
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }

        String ddl = Files.readString(script);

        assertThat(ddl).containsIgnoringCase("create table agrocalculator.soil_calculations");
        assertThat(ddl).containsIgnoringCase("method varchar(60) not null");
        assertThat(ddl).doesNotContainIgnoringCase("check");
    }
}
