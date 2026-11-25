package com.safralogic.backend.modules.visit.infrastructure.repository.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.spi.DelayedDropRegistryNotAvailableImpl;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * Os campos Java da visita e da operação foram renomeados para inglês, mas as colunas já existem no banco
 * (hora_inicio, proximas_etapas, usuario_id, nivel, visita_vinculada...) e nenhuma migração as renomeia. A DDL é
 * gerada offline pelo Hibernate a partir das entidades, sem conexão, e as colunas têm de continuar com os nomes de
 * sempre. Os nomes em português ficam por compatibilidade com o banco.
 */
class VisitAndOperationColumnNamesDdlTest {

    private static String ddl(Path tempDir, Class<?>... entities) throws IOException {
        Path script = tempDir.resolve("schema.sql");
        Map<String, Object> settings = Map.of(
                "hibernate.dialect", "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect",
                "hibernate.boot.allow_jdbc_metadata_access", "false",
                "jakarta.persistence.schema-generation.scripts.action", "create",
                "jakarta.persistence.schema-generation.scripts.create-target", script.toString());
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder().applySettings(settings).build();
        try {
            MetadataSources sources = new MetadataSources(registry);
            for (Class<?> entity : entities) {
                sources.addAnnotatedClass(entity);
            }
            Metadata metadata = sources.buildMetadata();
            SchemaManagementToolCoordinator.process(
                    metadata, registry, settings, DelayedDropRegistryNotAvailableImpl.INSTANCE);
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
        return Files.readString(script);
    }

    /** Corpo do {@code create table <name> (...)}, para conferir só as colunas daquela tabela. */
    private static String tableBody(String ddl, String table) {
        Matcher matcher = Pattern.compile("(?is)create table " + Pattern.quote(table) + " \\((.*?)\\);").matcher(ddl);
        assertThat(matcher.find()).as("create table " + table).isTrue();
        return matcher.group(1);
    }

    @Test
    void visits_keepTheirColumnNames(@TempDir Path tempDir) throws IOException {
        String ddl = ddl(tempDir, VisitJpaEntity.class, VisitDiagnosticItemJpaEntity.class,
                AgriculturalLibraryJpaEntity.class);

        String visits = tableBody(ddl, "visit.visits");
        for (String column : new String[] { "hora_inicio", "data_fim", "hora_fim", "diagnostico", "atividades",
                "proximas_etapas", "fotos", "usuario_id", "field_id", "cycle_id", "client_request_id" }) {
            assertThat(visits).as("coluna " + column).containsPattern("(?i)\\b" + column + "\\b");
        }
        assertThat(visits).doesNotContainPattern("(?i)\\b(start_time|end_date|end_time|diagnosis|activities|next_steps"
                + "|photos|user_id)\\b");
        assertThat(tableBody(ddl, "visit.visit_diagnostic_item")).containsPattern("(?i)\\bnivel\\b")
                .doesNotContainPattern("(?i)\\bseverity\\b");
    }

    @Test
    void operations_keepVisitaVinculada(@TempDir Path tempDir) throws IOException {
        String ddl = ddl(tempDir, OperationJpaEntity.class, FieldJpaEntity.class, FarmJpaEntity.class,
                ProducerJpaEntity.class);

        assertThat(tableBody(ddl, "operation.operations")).containsPattern("(?i)\\bvisita_vinculada\\b")
                .doesNotContainPattern("(?i)\\blinked_visit_id\\b");
    }
}
