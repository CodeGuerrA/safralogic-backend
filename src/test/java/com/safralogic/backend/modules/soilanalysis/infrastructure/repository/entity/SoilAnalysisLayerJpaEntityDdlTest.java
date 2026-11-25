package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity;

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
 * Mesmo bug do soil_calculations, agora no status da camada: com
 * @Enumerated(STRING) o Hibernate 6 gera CHECK (consistency_status IN (...)) e
 * o ddl-auto=update nunca a recria — o OUT_OF_RANGE do EXT-02 violaria o
 * banco existente no insert. A DDL é gerada offline, sem conexão.
 */
class SoilAnalysisLayerJpaEntityDdlTest {

    @Test
    void ddl_consistencyStatus_naoGeraCheckComListaDeStatus(@TempDir Path tempDir) throws IOException {
        Path script = tempDir.resolve("soil_analysis_layers.sql");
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
                    .addAnnotatedClass(SoilAnalysisLayerJpaEntity.class)
                    .buildMetadata();
            SchemaManagementToolCoordinator.process(
                    metadata, registry, settings, DelayedDropRegistryNotAvailableImpl.INSTANCE);
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }

        String ddl = Files.readString(script);

        assertThat(ddl).containsIgnoringCase("create table soilanalysis.soil_analysis_layers");
        assertThat(ddl).containsIgnoringCase("consistency_status varchar(20)");
        assertThat(ddl).containsIgnoringCase("out_of_range_values jsonb");
        // EXT-07: os extratores e a unidade da MO também sem CHECK (valor novo no enum não quebra o insert).
        assertThat(ddl).containsIgnoringCase("phosphorus_method varchar(20)");
        assertThat(ddl).containsIgnoringCase("potassium_method varchar(20)");
        assertThat(ddl).containsIgnoringCase("organic_matter_unit varchar(10)");
        // "check" solto casaria com a coluna index_checks; o que não pode existir é a cláusula.
        assertThat(ddl).doesNotContainPattern("(?i)\\bcheck\\s*\\(");
    }
}
