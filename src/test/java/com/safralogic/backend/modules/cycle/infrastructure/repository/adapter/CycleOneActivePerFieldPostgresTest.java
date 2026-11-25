package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;

import com.safralogic.backend.SafraLogicBackendApplication;
import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * O índice único parcial de docs/sql/2026-11-cycle-one-active-per-field.sql no Postgres de verdade: o H2 dos
 * outros testes não tem esse índice (o Hibernate não cria índice com WHERE). Pulado sem SYNC_PG_URL.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIfEnvironmentVariable(named = "SYNC_PG_URL", matches = "jdbc:postgresql://.+")
@Import({ SafraLogicBackendApplication.class, CyclePersistenceAdapter.class, CyclePersistenceMapperImpl.class })
class CycleOneActivePerFieldPostgresTest {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("SYNC_PG_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("SYNC_PG_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("SYNC_PG_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "com.safralogic.backend.shared.infrastructure.persistence.ConvertedEnumWithoutCheckPostgreSQLDialect");
    }

    @Autowired private CyclePersistenceAdapter persistence;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @Autowired private JdbcTemplate jdbc;

    private Cycle cycle(Long fieldId, CycleStatus status) {
        return Cycle.builder().fieldId(fieldId).name("Safra").culture("Soja")
                .startDate(LocalDate.of(2026, 10, 1)).status(status).createdBy("ana").build();
    }

    @Test
    void refusesSecondActiveCycleOfTheField_andAcceptsCompletedOnesAndOtherFields() {
        // O mesmo comando do script; DDL no Postgres é transacional e sai no rollback do teste.
        jdbc.execute("CREATE UNIQUE INDEX IF NOT EXISTS uk_cycles_one_active_per_field "
                + "ON cycles (field_id) WHERE status = 'ACTIVE'");
        Hierarchy ana = SyncTestSupport.persistHierarchy(em, tm, "ana-pg-one-active");
        Hierarchy bia = SyncTestSupport.persistHierarchy(em, tm, "bia-pg-one-active");

        persistence.save(cycle(ana.fieldId(), CycleStatus.COMPLETED));
        persistence.save(cycle(ana.fieldId(), CycleStatus.COMPLETED));
        persistence.save(cycle(ana.fieldId(), CycleStatus.ACTIVE));
        persistence.save(cycle(bia.fieldId(), CycleStatus.ACTIVE));

        CycleBusinessException error = catchThrowableOfType(CycleBusinessException.class,
                () -> persistence.save(cycle(ana.fieldId(), CycleStatus.ACTIVE)));

        assertThat(error.getCycleErrorCode()).isEqualTo(CycleErrorCode.CYCLE_ACTIVE_ALREADY_EXISTS);
    }
}
