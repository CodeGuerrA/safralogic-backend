package com.safralogic.backend.modules.zarc.infrastructure.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.safralogic.backend.shared.testsupport.ModuleSchemas;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import tools.jackson.databind.json.JsonMapper;
import com.safralogic.backend.modules.zarc.application.service.ImportZarcService;
import com.safralogic.backend.modules.zarc.infrastructure.persistence.ZarcWindowStoreProperties;
import com.safralogic.backend.modules.zarc.infrastructure.persistence.JdbcZarcWindowAdapter;
import com.safralogic.backend.modules.zarc.infrastructure.persistence.ZarcTestSchema;

/**
 * Prova contra o MAPA de verdade: o catálogo real, a descoberta das safras e a importação de UMA safra (a mais nova,
 * ~260 MB) num Postgres de verdade. Fica fora do build padrão (grupo "external"); para rodar:
 * {@code ./mvnw test -Dtest=MapaZarcRealCatalogIT -Dsurefire.excludedGroups=llm}.
 */
@Tag("external")
@Testcontainers(disabledWithoutDocker = true)
class MapaZarcRealCatalogIT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private JdbcTemplate jdbc;
    private JdbcZarcWindowAdapter database;
    private MapaZarcSourceAdapter source;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(ModuleSchemas.jdbcUrl(POSTGRES), POSTGRES.getUsername(),
                POSTGRES.getPassword());
        jdbc = new JdbcTemplate(dataSource);
        ZarcTestSchema.recreate(jdbc);
        ZarcSourceProperties properties = new ZarcSourceProperties("https://dados.agricultura.gov.br",
                "tabua-de-risco-zoneamento-agricola-de-risco-climatico", 20, 900, 1800, 10_485_760L, 1_073_741_824L, 65_536);
        ZarcHttpConfig config = new ZarcHttpConfig();
        ZarcUrlPolicy policy = config.zarcUrlPolicy(properties);
        source = config.mapaZarcSourceAdapter(properties, config.zarcHttpFetcher(properties, policy), policy,
                JsonMapper.builder().build());
        database = new JdbcZarcWindowAdapter(jdbc, new TransactionTemplate(new DataSourceTransactionManager(dataSource)),
                new ZarcWindowStoreProperties(2000));
    }

    @Test
    @DisplayName("Descobre as safras no catálogo real e importa a mais nova no Postgres")
    void execute_realCatalog_descobreEImportaANewestSeason() {
        List<String> safras = source.discoverSafras();
        System.out.println("ZARC-REAL safras descobertas: " + safras);
        assertTrue(safras.size() >= 2 && safras.contains("PERENE"), safras.toString());
        String newest = safras.get(0);

        ImportZarcService service = new ImportZarcService(source, database);
        long started = System.nanoTime();
        long written = service.execute(List.of(newest));
        Duration took = Duration.ofNanos(System.nanoTime() - started);

        String sha = database.loadedVersion(newest).orElseThrow();
        Long rows = jdbc.queryForObject("SELECT count(*) FROM zarc_planting_windows WHERE safra = ?", Long.class, newest);
        Long soyMg = jdbc.queryForObject("SELECT count(DISTINCT ibge_code) FROM zarc_planting_windows "
                + "WHERE safra = ? AND uf = 'MG' AND crop_code = '12016720000011'", Long.class, newest);
        System.out.println("ZARC-REAL safra=" + newest + " tempo=" + took.toSeconds() + "s gravadas=" + written
                + " linhas=" + rows + " municipiosMGcomSoja=" + soyMg + " sha256=" + sha);

        assertTrue(written > 0);
        assertEquals(written, rows);
        assertEquals(64, sha.length());
        assertTrue(soyMg > 0, "a janela de soja tem de existir em algum município de MG");
    }
}
