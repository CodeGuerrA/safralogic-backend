package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.safralogic.backend.shared.testsupport.ModuleSchemas;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Optional;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.safralogic.backend.modules.zarc.domain.model.PlantingManagement;
import com.safralogic.backend.modules.zarc.domain.model.SoilGroup;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCyclePlan;
import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

/**
 * O perfil do talhão e o plano da safra num Postgres de verdade: um registro por chave, regravar troca em vez de
 * duplicar. Sem Docker, a classe é ignorada.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({ ZarcFieldProfileJpaAdapter.class, ZarcCyclePlanJpaAdapter.class })
class ZarcPlanPersistenceTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> ModuleSchemas.jdbcUrl(POSTGRES));
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect");
    }

    @Autowired
    private ZarcFieldProfileJpaAdapter profiles;
    @Autowired
    private ZarcCyclePlanJpaAdapter plans;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("Talhão sem perfil salvo: vazio")
    void findByFieldId_semProfile_retornaVazio() {
        assertTrue(profiles.findByFieldId(9001L).isEmpty());
    }

    @Test
    @DisplayName("O perfil salvo volta igual, com e sem NM, e quem salvou fica registrado")
    void save_profileComOuSemLevel_voltaIgualERegistraQuemSalvou() {
        profiles.save(9002L, new ZarcFieldProfile(PlantingManagement.IRRIGADO, 3), "user-a");
        profiles.save(9003L, new ZarcFieldProfile(PlantingManagement.SEQUEIRO, null), "user-a");
        entityManager.flush();
        entityManager.clear();

        assertEquals(Optional.of(new ZarcFieldProfile(PlantingManagement.IRRIGADO, 3)), profiles.findByFieldId(9002L));
        assertEquals(Optional.of(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, null)), profiles.findByFieldId(9003L));
        assertEquals("user-a", jdbc.queryForObject("SELECT updated_by FROM zarc_field_profiles WHERE field_id = 9002",
                String.class));
    }

    @Test
    @DisplayName("O grupo de solo salvo volta igual (código numérico) e salvar sem ele o apaga")
    void save_profileComSoilGroup_voltaIgualEApagaSemOSolo() {
        profiles.save(9005L, new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2, SoilGroup.AD2), "user-a");
        entityManager.flush();
        entityManager.clear();

        assertEquals(Optional.of(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2, SoilGroup.AD2)),
                profiles.findByFieldId(9005L));
        assertEquals(12, jdbc.queryForObject("SELECT soil_code FROM zarc_field_profiles WHERE field_id = 9005",
                Integer.class));

        profiles.save(9005L, new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2), "user-a");
        entityManager.flush();
        entityManager.clear();

        assertEquals(Optional.of(new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2)), profiles.findByFieldId(9005L));
    }

    @Test
    @DisplayName("Salvar o mesmo perfil duas vezes deixa uma linha só, e salvar outro troca o anterior")
    void save_sameProfileTwice_mantemUmaRowSo() {
        profiles.save(9004L, new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2), "user-a");
        profiles.save(9004L, new ZarcFieldProfile(PlantingManagement.SEQUEIRO, 2), "user-a");
        entityManager.flush();
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM zarc_field_profiles WHERE field_id = 9004",
                Integer.class));

        profiles.save(9004L, new ZarcFieldProfile(PlantingManagement.IRRIGADO, null), "user-a");
        entityManager.flush();
        entityManager.clear();

        assertEquals(Optional.of(new ZarcFieldProfile(PlantingManagement.IRRIGADO, null)), profiles.findByFieldId(9004L));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM zarc_field_profiles WHERE field_id = 9004",
                Integer.class));
    }

    @Test
    @DisplayName("O plano da safra volta igual; regravar troca o grupo e a data sem duplicar")
    void save_plan_voltaIgualESubstituiSemDuplicar() {
        assertTrue(plans.findByCycleId(8001L).isEmpty());

        plans.save(8001L, new ZarcCyclePlan(20, LocalDate.of(2026, 10, 15)), "user-a");
        plans.save(8001L, new ZarcCyclePlan(20, LocalDate.of(2026, 10, 15)), "user-a");
        entityManager.flush();
        entityManager.clear();
        assertEquals(Optional.of(new ZarcCyclePlan(20, LocalDate.of(2026, 10, 15))), plans.findByCycleId(8001L));

        plans.save(8001L, new ZarcCyclePlan(24, LocalDate.of(2026, 11, 2)), "user-b");
        entityManager.flush();
        entityManager.clear();

        assertEquals(Optional.of(new ZarcCyclePlan(24, LocalDate.of(2026, 11, 2))), plans.findByCycleId(8001L));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM zarc_cycle_plans WHERE cycle_id = 8001",
                Integer.class));
    }
}
