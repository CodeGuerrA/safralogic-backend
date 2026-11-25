package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.safralogic.backend.shared.testsupport.ModuleSchemas;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.safralogic.backend.modules.zarc.domain.model.MunicipalityWindow;
import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.PlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.RiskLevel;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;

/**
 * As consultas e a troca de safra contra um Postgres de verdade (o dialeto importa: DISTINCT ON, ON CONFLICT). As
 * tabelas vêm do {@link ZarcTestSchema}. Sem Docker, a classe é ignorada.
 */
@Testcontainers(disabledWithoutDocker = true)
class JdbcZarcWindowAdapterTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final long UBERLANDIA = 3170206L;
    private static final long UBERABA = 3170107L;

    private JdbcTemplate jdbc;
    private JdbcZarcWindowAdapter adapter;

    @BeforeEach
    void createSchema() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(ModuleSchemas.jdbcUrl(POSTGRES), POSTGRES.getUsername(),
                POSTGRES.getPassword());
        jdbc = new JdbcTemplate(dataSource);
        ZarcTestSchema.recreate(jdbc);
        adapter = new JdbcZarcWindowAdapter(jdbc, new TransactionTemplate(new DataSourceTransactionManager(dataSource)),
                new ZarcWindowStoreProperties(2));
    }

    private static MunicipalityWindow row(long ibge, String name, String safra, ZarcCrop crop, SoilGroup soil,
            int cycle) {
        List<RiskLevel> risks = new ArrayList<>(Collections.nCopies(36, RiskLevel.NONE));
        risks.set(28, RiskLevel.RISK_20);
        return new MunicipalityWindow(new ZarcMunicipality(ibge, name, "MG"),
                new PlantingWindow(safra, crop, ibge, soil, cycle, "Port.1", risks));
    }

    private void load(String safra, String version, MunicipalityWindow... rows) {
        adapter.replaceSafra(safra, version, List.of(rows).iterator());
    }

    @Test
    @DisplayName("Município que saiu do zoneamento na safra nova fica sem janela, não com a janela da safra antiga")
    void findLatestWindows_municipalityForaDaNewSeason_retornaSemWindow() {
        load("2025/2026", "v1", row(UBERLANDIA, "Uberlândia", "2025/2026", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20),
                row(UBERABA, "Uberaba", "2025/2026", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));
        load("2026/2027", "v2", row(UBERABA, "Uberaba", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));

        assertTrue(adapter.findLatestWindows(UBERLANDIA, List.of(ZarcCrop.SOYBEAN)).isEmpty());
        List<PlantingWindow> uberaba = adapter.findLatestWindows(UBERABA, List.of(ZarcCrop.SOYBEAN));
        assertEquals(1, uberaba.size());
        assertEquals("2026/2027", uberaba.get(0).safra());
    }

    @Test
    @DisplayName("Cada cultura usa a sua safra vigente: soja na nova, café na PERENE")
    void findLatestWindows_cropsDeSeasonsDiferentes_usaACurrentSeasonDeCada() {
        load("2026/2027", "v1", row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));
        load("PERENE", "v1", row(UBERLANDIA, "Uberlândia", "PERENE", ZarcCrop.COFFEE_ARABICA, SoilGroup.TYPE_2, 13));

        List<PlantingWindow> windows = adapter.findLatestWindows(UBERLANDIA,
                List.of(ZarcCrop.SOYBEAN, ZarcCrop.COFFEE_ARABICA));

        assertEquals(List.of("2026/2027", "PERENE"), windows.stream().map(PlantingWindow::safra).sorted().toList());
    }

    @Test
    @DisplayName("Município com a mesma chave em duas cargas devolve uma linha só, com o nome da carga mais recente")
    void findMunicipality_sameKeyEmDuasLoads_retornaUmaRowComNewestName() {
        load("2025/2026", "v1", row(UBERLANDIA, "UBERLANDIA", "2025/2026", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));
        load("2026/2027", "v2", row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20),
                row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD5, 20));

        Optional<ZarcMunicipality> found = adapter.findMunicipality(ZarcCrop.normalize("Uberlândia"), "MG");

        assertEquals(new ZarcMunicipality(UBERLANDIA, "Uberlândia", "MG"), found.orElseThrow());
    }

    @Test
    @DisplayName("Dois municípios diferentes com a mesma chave e UF continuam ambíguos: sem resposta")
    void findMunicipality_ambiguousKey_retornaVazio() {
        load("2026/2027", "v1", row(UBERLANDIA, "Bom Jesus", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20),
                row(UBERABA, "Bom Jesus", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));

        assertTrue(adapter.findMunicipality("bom jesus", "MG").isEmpty());
    }

    @Test
    @DisplayName("A versão da fonte é gravada junto com a safra e some se a safra perde as linhas")
    void loadedVersion_afterReplaceSafra_acompanhaASeason() {
        assertTrue(adapter.loadedVersion("2026/2027").isEmpty());

        load("2026/2027", "2026-11-10T03:00:00", row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN,
                SoilGroup.AD3, 20));
        assertEquals(Optional.of("2026-11-10T03:00:00"), adapter.loadedVersion("2026/2027"));

        load("2026/2027", "2026-11-17T03:00:00", row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN,
                SoilGroup.AD3, 20));
        assertEquals(Optional.of("2026-11-17T03:00:00"), adapter.loadedVersion("2026/2027"));

        jdbc.update("DELETE FROM zarc_planting_windows");
        assertTrue(adapter.loadedVersion("2026/2027").isEmpty(), "sem linhas, a versão anotada não vale");
    }

    @Test
    @DisplayName("Versão nula (fonte sem data) apaga a anotação: a safra volta a ser carregada sempre")
    void replaceSafra_nullVersion_apagaANote() {
        load("2026/2027", "v1", row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));

        load("2026/2027", null, row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));

        assertTrue(adapter.loadedVersion("2026/2027").isEmpty());
    }

    @Test
    @DisplayName("Falha no meio da carga desfaz tudo: a safra antiga e a versão antiga ficam")
    void replaceSafra_failureNoMeioDaLoad_mantemSeasonEVersionAntigas() {
        load("2026/2027", "antiga", row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));
        Iterator<MunicipalityWindow> breaking = new Iterator<>() {
            private int served;

            @Override
            public boolean hasNext() {
                return true;
            }

            @Override
            public MunicipalityWindow next() {
                if (++served > 3) {
                    throw new IllegalStateException("linha ilegível");
                }
                return row(UBERABA, "Uberaba", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20 + served);
            }
        };

        assertThrows(IllegalStateException.class, () -> adapter.replaceSafra("2026/2027", "nova", breaking));

        assertEquals(Optional.of("antiga"), adapter.loadedVersion("2026/2027"));
        assertEquals(1, adapter.findLatestWindows(UBERLANDIA, List.of(ZarcCrop.SOYBEAN)).size());
    }

    @Test
    @DisplayName("Chave repetida na tábua é ignorada e não conta nas gravadas (lote de 2 linhas)")
    void replaceSafra_duplicateKeys_ignoraENaoConta() {
        MunicipalityWindow same = row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20);

        long written = adapter.replaceSafra("2026/2027", "v1", List.of(same, same, same).iterator());

        assertEquals(1L, written);
    }

    // ---- manejo e nível de manejo ----

    private static MunicipalityWindow managed(PlantingManagement management, Integer level) {
        List<RiskLevel> risks = new ArrayList<>(Collections.nCopies(36, RiskLevel.NONE));
        risks.set(28, RiskLevel.RISK_20);
        return new MunicipalityWindow(new ZarcMunicipality(UBERLANDIA, "Uberlândia", "MG"),
                new PlantingWindow("2026/2027", ZarcCrop.SOYBEAN, UBERLANDIA, SoilGroup.AD3, 21, "Port.1", risks,
                        management, level));
    }

    @Test
    @DisplayName("A mesma chave com 4 NM e com os dois manejos grava uma linha para cada, sem se misturar")
    void replaceSafra_sameKeyComManagementELevelDiferentes_gravaUmaRowParaCada() {
        List<MunicipalityWindow> rows = List.of(managed(PlantingManagement.SEQUEIRO, 1),
                managed(PlantingManagement.SEQUEIRO, 2), managed(PlantingManagement.SEQUEIRO, 3),
                managed(PlantingManagement.SEQUEIRO, 4), managed(PlantingManagement.IRRIGADO, null),
                managed(PlantingManagement.SEQUEIRO, null));

        long written = adapter.replaceSafra("2026/2027", "v1", rows.iterator());
        List<PlantingWindow> found = adapter.findLatestWindows(UBERLANDIA, List.of(ZarcCrop.SOYBEAN));

        assertEquals(6L, written);
        assertEquals(6, found.size());
        assertEquals(List.of(1, 2, 3, 4), found.stream()
                .filter(w -> w.management() == PlantingManagement.SEQUEIRO && w.managementLevel() != null)
                .map(PlantingWindow::managementLevel).sorted().toList());
        assertEquals(1, found.stream().filter(w -> w.management() == PlantingManagement.IRRIGADO).count());
        assertEquals(2, found.stream().filter(w -> w.managementLevel() == null).count());
    }

    @Test
    @DisplayName("Repetir o mesmo manejo e NM continua sendo chave repetida")
    void replaceSafra_sameManagementELevel_contaComoDuplicate() {
        MunicipalityWindow nm1 = managed(PlantingManagement.SEQUEIRO, 1);

        assertEquals(1L, adapter.replaceSafra("2026/2027", "v1", List.of(nm1, nm1).iterator()));
    }

    // ---- limpeza das safras que saíram da seleção ----

    private void loadThreeSafras() {
        load("2024/2025", "h24", row(UBERLANDIA, "Uberlândia", "2024/2025", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));
        load("2025/2026", "h25", row(UBERLANDIA, "Uberlândia", "2025/2026", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));
        load("2026/2027", "h26", row(UBERLANDIA, "Uberlândia", "2026/2027", ZarcCrop.SOYBEAN, SoilGroup.AD3, 20));
        load("PERENE", "hp", row(UBERLANDIA, "Uberlândia", "PERENE", ZarcCrop.COFFEE_ARABICA, SoilGroup.TYPE_2, 13));
    }

    private List<String> safrasInTable() {
        return jdbc.queryForList("SELECT DISTINCT safra FROM zarc_planting_windows ORDER BY safra", String.class);
    }

    private List<String> versionsInTable() {
        return jdbc.queryForList("SELECT safra FROM zarc_source_versions ORDER BY safra", String.class);
    }

    @Test
    @DisplayName("Limpeza apaga a safra antiga que saiu da seleção, com a impressão digital, e mantém as outras e a PERENE")
    void removeOutdatedSafras_olderForaDaSelection_apagaSoElas() {
        loadThreeSafras();

        long removed = adapter.removeOutdatedSafras(List.of("2026/2027", "2025/2026", "PERENE"));

        assertEquals(1L, removed);
        assertEquals(List.of("2025/2026", "2026/2027", "PERENE"), safrasInTable());
        assertEquals(List.of("2025/2026", "2026/2027", "PERENE"), versionsInTable());
    }

    @Test
    @DisplayName("Trava (b): safra mais nova que a mais nova da seleção nunca é apagada (recurso vigente renomeado)")
    void removeOutdatedSafras_newerQueASelection_naoApaga() {
        loadThreeSafras();
        // o MAPA renomeou o recurso da 2026/2027: a seleção achou só 2025/2026 e 2024/2025
        long removed = adapter.removeOutdatedSafras(List.of("2025/2026", "2024/2025", "PERENE"));

        assertEquals(0L, removed);
        assertEquals(List.of("2024/2025", "2025/2026", "2026/2027", "PERENE"), safrasInTable());
        assertEquals(List.of("2024/2025", "2025/2026", "2026/2027", "PERENE"), versionsInTable());
    }

    @Test
    @DisplayName("A PERENE nunca é apagada pela limpeza, mesmo fora da seleção")
    void removeOutdatedSafras_perennial_naoApaga() {
        loadThreeSafras();

        adapter.removeOutdatedSafras(List.of("2026/2027", "2025/2026"));

        assertTrue(safrasInTable().contains("PERENE"));
        assertTrue(versionsInTable().contains("PERENE"));
    }

    @Test
    @DisplayName("Seleção sem nenhuma safra de ano é recusada e nada é apagado")
    void removeOutdatedSafras_semYearlySeason_recusaESemApagar() {
        loadThreeSafras();

        assertThrows(IllegalArgumentException.class, () -> adapter.removeOutdatedSafras(List.of("PERENE")));
        assertThrows(IllegalArgumentException.class, () -> adapter.removeOutdatedSafras(List.of()));

        assertEquals(4, safrasInTable().size());
    }
}
