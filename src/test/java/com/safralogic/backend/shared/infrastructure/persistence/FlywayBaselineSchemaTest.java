package com.safralogic.backend.shared.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.Properties;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

/**
 * A Fase 1 do Flyway num Postgres de verdade, com os usuários do db/bootstrap e não com o superusuário do
 * container (que esconderia permissão faltando):
 * <ul>
 * <li>banco vazio: o Flyway, como safralogic_migrator, cria tudo pela V1, e o Hibernate, como safralogic_app,
 * confere as entidades (ddl-auto=validate); se faltar coluna, o contexto nem sobe;</li>
 * <li>banco que já tem dados e nenhum histórico (o de hoje): o Flyway marca a linha de base, não roda a V1, não
 * toca nos dados e aplica a V2 (os scripts de docs/sql que faltavam);</li>
 * <li>banco em que os scripts de docs/sql já rodaram à mão (o caso provável de produção): a V2 passa sem erro e
 * deixa o mesmo resultado;</li>
 * <li>a aplicação lê e grava, mas não cria nem apaga tabela, e não é superusuário.</li>
 * </ul>
 * Sem Docker, a classe é ignorada.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class FlywayBaselineSchemaTest {

    private static final String MIGRATOR_PASSWORD = "migrator-test";
    private static final String APP_PASSWORD = "app-test";
    private static final String LEGACY_DB = "legado";
    private static final String LEGACY_WITH_SCRIPTS_DB = "legado_com_scripts";
    private static final String MIGRATED_BEFORE_BOOTSTRAP_DB = "migrado_antes_do_bootstrap";
    private static final String MODULE_SEARCH_PATH = "public, agrilibrary, agrocalculator, alert, cycle, farm, field, "
            + "inventory, operation, producer, reports, soilanalysis, sync, account, visit, zarc";
    private static final String[] MANUAL_SCRIPTS = { "2026-11-agri-library-unique-name.sql",
            "2026-11-cycle-one-active-per-field.sql", "2026-11-producer-unique-among-active.sql",
            "2026-11-report-status.sql" };

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withEnv("DB_MIGRATOR_PASSWORD", MIGRATOR_PASSWORD)
            .withEnv("DB_APP_PASSWORD", APP_PASSWORD)
            .withCopyFileToContainer(MountableFile.forHostPath(Path.of("db/bootstrap/00_bootstrap.sql")),
                    "/bootstrap/00_bootstrap.sql")
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/migration/V1__baseline.sql"),
                    "/bootstrap/V1__baseline.sql")
            .withCopyFileToContainer(MountableFile.forHostPath(Path.of("docs/sql")), "/docs-sql");

    /**
     * Roda antes do contexto do Spring (que sobe o Flyway): o bootstrap no banco vazio do teste e, num segundo
     * banco, o retrato do banco de hoje (V1 aplicada pelo superusuário, com um registro, sem histórico do Flyway)
     * seguido do mesmo bootstrap, que passa as tabelas para o migrator.
     */
    @BeforeAll
    static void bootstrap() throws Exception {
        psql(POSTGRES.getDatabaseName(), "-f", "/bootstrap/00_bootstrap.sql");

        psql(POSTGRES.getDatabaseName(), "-c", "CREATE DATABASE " + LEGACY_DB);
        psql(LEGACY_DB, "-f", "/bootstrap/V1__baseline.sql");
        psql(LEGACY_DB, "-c", "INSERT INTO agricultural_library (active, name, type, user_id) "
                + "VALUES (true, 'Ferrugem asiática', 'DISEASE', 'user-legado')");
        // Os CHECK antigos de enum que o ddl-auto=update deixou nos bancos de antes (memória hibernate-check-de-enum).
        psql(LEGACY_DB, "-c", "ALTER TABLE soil_calculations ADD CONSTRAINT soil_calculations_method_check "
                + "CHECK (method IN ('SOIL_FERTILITY_INDICES')) NOT VALID");
        psql(LEGACY_DB, "-c", "ALTER TABLE soil_analysis_layers ADD CONSTRAINT "
                + "soil_analysis_layers_consistency_status_check CHECK (consistency_status IN ('OK')) NOT VALID");
        psql(LEGACY_DB, "-c", "ALTER TABLE alerts ADD CONSTRAINT alerts_type_check "
                + "CHECK (type IN ('OVERDUE_OPERATION')) NOT VALID");
        psql(LEGACY_DB, "-f", "/bootstrap/00_bootstrap.sql");

        psql(POSTGRES.getDatabaseName(), "-c", "CREATE DATABASE " + LEGACY_WITH_SCRIPTS_DB);
        psql(LEGACY_WITH_SCRIPTS_DB, "-f", "/bootstrap/V1__baseline.sql");
        for (String script : MANUAL_SCRIPTS) {
            psql(LEGACY_WITH_SCRIPTS_DB, "-f", "/docs-sql/" + script);
        }
        psql(LEGACY_WITH_SCRIPTS_DB, "-f", "/bootstrap/00_bootstrap.sql");

        // O banco de desenvolvimento do docker-compose: migrado pelo superusuário, e só depois passado ao bootstrap.
        psql(POSTGRES.getDatabaseName(), "-c", "CREATE DATABASE " + MIGRATED_BEFORE_BOOTSTRAP_DB);
        Flyway.configure().dataSource(url(MIGRATED_BEFORE_BOOTSTRAP_DB), POSTGRES.getUsername(), POSTGRES.getPassword())
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                .load().migrate();
        psql(MIGRATED_BEFORE_BOOTSTRAP_DB, "-f", "/bootstrap/00_bootstrap.sql");
    }

    private static void psql(String database, String... command) throws Exception {
        String[] args = new String[5 + command.length];
        args[0] = "psql";
        args[1] = "-v";
        args[2] = "ON_ERROR_STOP=1";
        args[3] = "-U" + POSTGRES.getUsername();
        args[4] = "-d" + database;
        System.arraycopy(command, 0, args, 5, command.length);
        ExecResult result = POSTGRES.execInContainer(args);
        assertThat(result.getExitCode()).as("psql %s: %s", String.join(" ", command), result.getStderr()).isZero();
    }

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "safralogic_app");
        registry.add("spring.datasource.password", () -> APP_PASSWORD);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.flyway.user", () -> "safralogic_migrator");
        registry.add("spring.flyway.password", () -> MIGRATOR_PASSWORD);
        registry.add("spring.flyway.baseline-on-migrate", () -> "true");
        registry.add("spring.flyway.baseline-version", () -> "1");
        // A V4 usa CREATE INDEX CONCURRENTLY (fora de transação): sem isto o Flyway segura a trava na própria transação.
        registry.add("spring.flyway.postgresql.transactional-lock", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect",
                () -> "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect");
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("Banco vazio: a V1 a V5 rodam pelo migrator, cada tabela vai para o schema do módulo e as entidades validam")
    void emptyDatabase_migrationsCreateTheSchema_andEntitiesValidate() throws SQLException {
        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "safralogic_migrator",
                MIGRATOR_PASSWORD); Statement statement = connection.createStatement()) {
            assertThat(single(statement, "SELECT string_agg(version || ':' || installed_by, ',' ORDER BY installed_rank) "
                    + "FROM flyway_schema_history WHERE success"))
                    .isEqualTo("1:safralogic_migrator,2:safralogic_migrator,3:safralogic_migrator,4:safralogic_migrator,5:safralogic_migrator");
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_tables WHERE schemaname = 'public' "
                + "AND tablename <> 'flyway_schema_history'", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_tables WHERE schemaname NOT IN "
                + "('public', 'pg_catalog', 'information_schema') AND tableowner = 'safralogic_migrator'", Integer.class))
                .isEqualTo(23);
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT schemaname) FROM pg_tables WHERE schemaname NOT IN "
                + "('public', 'pg_catalog', 'information_schema')", Integer.class)).isEqualTo(15);
    }

    @Test
    @DisplayName("Banco vazio: nenhuma chave estrangeira entre módulos (a da visita com o item diagnóstico, do mesmo módulo, fica)")
    void emptyDatabase_hasNoCrossModuleForeignKeys() {
        assertThat(jdbc.queryForObject(CROSS_MODULE_FOREIGN_KEYS, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_constraint WHERE conname = 'fk_visit_diagnostic_item_visit'",
                Integer.class)).isEqualTo(1);
        // O ID que deixou de ser chave estrangeira continua com índice (V4, criado sem travar a escrita).
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid "
                + "WHERE c.relname = 'idx_visit_diagnostic_item_agrilibrary_id' AND i.indisvalid", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Banco vazio: os índices dos scripts manuais existem, e as unicidades antigas do produtor não")
    void emptyDatabase_hasTheIndexesTheHibernateDidNotCreate() {
        assertThat(jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE (indexname LIKE 'uk\\_%' OR indexname LIKE 'idx\\_sync\\_feed\\_reports%')", String.class))
                .contains(EXPECTED_INDEXES)
                .doesNotContain("uk_producers_user_document", "uk_producers_user_email", "idx_sync_feed_reports");
    }

    private static final String[] EXPECTED_INDEXES = { "uk_agri_library_user_name_active",
            "uk_cycles_one_active_per_field", "uk_producers_user_document_active", "uk_producers_user_email_active",
            "idx_sync_feed_reports_v2" };

    @Test
    @DisplayName("A aplicação lê e grava dados")
    void app_readsAndWritesData() {
        jdbc.update("INSERT INTO agricultural_library (active, name, type, user_id) VALUES (true, 'Lagarta', 'PEST', 'u')");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM agricultural_library WHERE user_id = 'u'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("A aplicação não cria tabela")
    void app_cannotCreateTable() {
        assertThatThrownBy(() -> jdbc.execute("CREATE TABLE invasora (id int)"))
                .rootCause().hasMessageContaining("permission denied");
    }

    @Test
    @DisplayName("A aplicação não apaga tabela")
    void app_cannotDropTable() {
        assertThatThrownBy(() -> jdbc.execute("DROP TABLE agricultural_library CASCADE"))
                .rootCause().hasMessageContaining("must be owner");
    }

    @Test
    @DisplayName("A aplicação não lê nem apaga o histórico do Flyway (callback afterMigrate)")
    void app_cannotTouchFlywayHistory() {
        assertThatThrownBy(() -> jdbc.queryForList("SELECT * FROM flyway_schema_history"))
                .rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM flyway_schema_history"))
                .rootCause().hasMessageContaining("permission denied");
    }

    @Test
    @DisplayName("A aplicação não é superusuário e tem search_path e tempos-limite fixos")
    void app_isNotSuperuser_andHasDefenceInDepthSettings() {
        assertThat(jdbc.queryForObject("SELECT rolsuper FROM pg_roles WHERE rolname = current_user", Boolean.class))
                .isFalse();
        assertThat(jdbc.queryForObject("SHOW search_path", String.class)).isEqualTo(MODULE_SEARCH_PATH);
        assertThat(jdbc.queryForObject("SHOW statement_timeout", String.class)).isEqualTo("30s");
        assertThat(jdbc.queryForObject("SHOW lock_timeout", String.class)).isEqualTo("10s");
    }

    @Test
    @DisplayName("Banco que já tem dados e nenhum histórico: linha de base na V1, só a V2 a V5 rodam, o dado fica e os CHECK antigos saem")
    void existingDatabase_isBaselined_andOnlyLaterMigrationsRun() throws SQLException {
        MigrateResult result = migrate(LEGACY_DB);

        assertThat(result.migrationsExecuted).isEqualTo(4);
        try (Connection connection = DriverManager.getConnection(url(LEGACY_DB), "safralogic_app", APP_PASSWORD);
                Statement statement = connection.createStatement()) {
            assertThat(single(statement, "SELECT name FROM agricultural_library WHERE user_id = 'user-legado'"))
                    .isEqualTo("Ferrugem asiática");
            assertThat(single(statement, MISSING_INDEXES)).isEqualTo("0");
            assertThat(single(statement, CROSS_MODULE_FOREIGN_KEYS)).isEqualTo("0");
            assertThat(single(statement, "SELECT count(*) FROM pg_constraint WHERE conname IN "
                    + "('soil_calculations_method_check', 'soil_analysis_layers_consistency_status_check', "
                    + "'alerts_type_check')")).isEqualTo("0");
        }
        assertThat(history(LEGACY_DB)).isEqualTo("BASELINE:1,SQL:2,SQL:3,SQL:4,SQL:5");
    }

    @Test
    @DisplayName("Banco em que os scripts de docs/sql já rodaram à mão: a V2 passa sem erro, com o mesmo resultado")
    void databaseWithManualScripts_v2IsIdempotent() throws SQLException {
        MigrateResult result = migrate(LEGACY_WITH_SCRIPTS_DB);

        assertThat(result.migrationsExecuted).isEqualTo(4);
        try (Connection connection = DriverManager.getConnection(url(LEGACY_WITH_SCRIPTS_DB), "safralogic_app",
                APP_PASSWORD); Statement statement = connection.createStatement()) {
            assertThat(single(statement, MISSING_INDEXES)).isEqualTo("0");
        }
        assertThat(history(LEGACY_WITH_SCRIPTS_DB)).isEqualTo("BASELINE:1,SQL:2,SQL:3,SQL:4,SQL:5");
    }

    @Test
    @DisplayName("Sem a role do bootstrap, o caminho do pool (application.properties) acha a tabela de cada módulo")
    void connectionWithoutRoleSearchPath_findsModuleTables_withThePoolInitSql() throws Exception {
        String initSql = mainProperty("spring.datasource.hikari.connection-init-sql");
        assertThat(initSql).isEqualTo("SET search_path TO " + MODULE_SEARCH_PATH);

        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword()); Statement statement = connection.createStatement()) {
            assertThatThrownBy(() -> single(statement, "SELECT count(*) FROM fields"))
                    .hasMessageContaining("does not exist");
            statement.execute(initSql);
            assertThat(single(statement, "SELECT count(*) FROM fields f JOIN farms fa ON fa.id = f.farm_id "
                    + "JOIN producers p ON p.id = fa.producer_id")).isEqualTo("0");
        }
    }

    @Test
    @DisplayName("Banco migrado antes do bootstrap: os schemas passam ao migrator, que segue alterando as tabelas")
    void databaseMigratedBeforeBootstrap_schemasBelongToMigrator_andMigratorCanAlterTables() throws SQLException {
        try (Connection connection = DriverManager.getConnection(url(MIGRATED_BEFORE_BOOTSTRAP_DB), "safralogic_migrator",
                MIGRATOR_PASSWORD); Statement statement = connection.createStatement()) {
            assertThat(single(statement, "SELECT count(*) FROM pg_namespace WHERE nspname IN ('farm', 'field', "
                    + "'account', 'zarc') AND pg_get_userbyid(nspowner) <> 'safralogic_migrator'")).isEqualTo("0");
            statement.execute("ALTER TABLE farm.farms ADD COLUMN probe integer");
            statement.execute("ALTER TABLE farm.farms DROP COLUMN probe");
        }
    }

    /** A propriedade como ela vai para produção: o application.properties de testes substitui o de main no classpath. */
    private static String mainProperty(String key) throws Exception {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(Path.of("src/main/resources/application.properties"))) {
            properties.load(reader);
        }
        return properties.getProperty(key);
    }

    /** As FKs entre módulos (a V3 as derruba); a visit_diagnostic_item.visit_id é do mesmo módulo e fica. */
    private static final String CROSS_MODULE_FOREIGN_KEYS = "SELECT count(*) FROM pg_constraint c "
            + "JOIN pg_class t ON t.oid = c.conrelid WHERE c.contype = 'f' AND t.relname IN "
            + "('operations', 'cycles', 'fields', 'farms') OR c.conname = 'fk_visit_diagnostic_item_agrilibrary'";

    private static final String HISTORY =
            "SELECT string_agg(type || ':' || version, ',' ORDER BY installed_rank) FROM flyway_schema_history";
    private static final String MISSING_INDEXES = "SELECT count(*) FROM unnest(ARRAY['" + String.join("','", EXPECTED_INDEXES)
            + "']) AS expected(name) WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE indexname = expected.name)";

    /** O mesmo Flyway da aplicação (application.properties), rodado como o migrator. */
    private static MigrateResult migrate(String database) {
        return Flyway.configure()
                .dataSource(url(database), "safralogic_migrator", MIGRATOR_PASSWORD)
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                .load()
                .migrate();
    }

    /** O histórico só o migrator lê: a aplicação perde o acesso no afterMigrate.sql. */
    private static String history(String database) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url(database), "safralogic_migrator", MIGRATOR_PASSWORD);
                Statement statement = connection.createStatement()) {
            return single(statement, HISTORY);
        }
    }

    private static String url(String database) {
        return POSTGRES.getJdbcUrl().replace("/" + POSTGRES.getDatabaseName(), "/" + database);
    }

    private static String single(Statement statement, String sql) throws SQLException {
        try (ResultSet rows = statement.executeQuery(sql)) {
            assertThat(rows.next()).as(sql).isTrue();
            String value = rows.getString(1);
            assertThat(rows.next()).as("mais de uma linha em %s", sql).isFalse();
            return value;
        }
    }
}
