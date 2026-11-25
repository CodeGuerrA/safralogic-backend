package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapperImpl;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/** A colheita da safra (sacas, área colhida e preço) é gravada e lida de volta. */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, CyclePersistenceAdapter.class, CycleQueryAdapter.class, CyclePersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CycleHarvestPersistenceTest {

    @Autowired private CyclePersistenceAdapter persistence;
    @Autowired private CycleQueryAdapter query;
    @Autowired private CycleRepository repository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;

    private Hierarchy ana;

    @BeforeEach
    void setup() {
        repository.deleteAll();
        ana = SyncTestSupport.persistHierarchy(em, tm, "ana");
    }

    @Test
    void theHarvestIsStoredAndReadBack() {
        Cycle cycle = persistence.save(Cycle.builder().fieldId(ana.fieldId()).name("Safra").culture("Soja")
                .startDate(LocalDate.of(2025, 10, 1)).status(CycleStatus.ACTIVE).createdBy("ana").build());

        cycle.recordHarvest(new BigDecimal("500.50"), new BigDecimal("8.2500"), new BigDecimal("70.00"),
                new BigDecimal("10"));
        persistence.save(cycle);

        Cycle loaded = query.findById(cycle.getId()).orElseThrow();
        assertThat(loaded.getHarvestedBags()).isEqualByComparingTo("500.50");
        assertThat(loaded.getHarvestedAreaHectares()).isEqualByComparingTo("8.25");
        assertThat(loaded.getSalePricePerBag()).isEqualByComparingTo("70.00");
        assertThat(repository.findById(cycle.getId()).orElseThrow().getUpdatedAt()).isNotNull();
    }

    @Test
    void theExpectedPriceIsStoredReadBackAndCleared() {
        Cycle cycle = persistence.save(Cycle.builder().fieldId(ana.fieldId()).name("Safra").culture("Soja")
                .startDate(LocalDate.of(2025, 10, 1)).status(CycleStatus.ACTIVE).createdBy("ana").build());

        cycle.changeExpectedSalePrice(new BigDecimal("120.50"));
        persistence.save(cycle);

        Cycle loaded = query.findById(cycle.getId()).orElseThrow();
        assertThat(loaded.getExpectedSalePricePerBag()).isEqualByComparingTo("120.50");

        loaded.changeExpectedSalePrice(null);
        persistence.save(loaded);

        assertThat(query.findById(cycle.getId()).orElseThrow().getExpectedSalePricePerBag()).isNull();
    }
}
