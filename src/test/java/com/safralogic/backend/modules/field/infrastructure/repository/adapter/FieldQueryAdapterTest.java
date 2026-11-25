package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetailsImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, FieldQueryAdapter.class, FieldPersistenceMapperImpl.class, FieldMapperDetailsImpl.class })
class FieldQueryAdapterTest {

        @Autowired
        private FieldQueryAdapter adapter;

        @Autowired
        private FieldRepository repository;

        @Autowired
        private TestEntityManager entityManager;

        private FarmJpaEntity farm1;
        private FarmJpaEntity farm2;

        @BeforeEach
        void setup() {
                repository.deleteAll();

                ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
                producer.setId(null);
                producer.setUserId("user-test");
                producer = entityManager.persistAndFlush(producer);

                farm1 = FarmJpaEntity.builder()
                                .name("Farm 1").city("C1").state("ST").producerId(producer.getId()).userId("user-test")
                                .active(true).build();
                farm1 = entityManager.persistAndFlush(farm1);

                farm2 = FarmJpaEntity.builder()
                                .name("Farm 2").city("C2").state("ST").producerId(producer.getId()).userId("user-test")
                                .active(true).build();
                farm2 = entityManager.persistAndFlush(farm2);
        }

        @Test
        void should_findById_andReturnEmptyIfNotFound() {
                Optional<Field> result = adapter.findById(999L);
                assertThat(result).isEmpty();
        }

        @Test
        void should_findById_andReturnField() {
                FieldJpaEntity entity = FieldJpaEntity.builder()
                                .farmId(farm1.getId())
                                .identification("F1")
                                .area(BigDecimal.TEN)
                                .soilType("S")
                                .active(true)
                                .build();
                entity = entityManager.persistAndFlush(entity);

                Optional<Field> result = adapter.findById(entity.getId());

                assertThat(result).isPresent();
                assertThat(result.get().getIdentification()).isEqualTo("F1");
        }

        @Test
        void should_notFindById_whenFieldIsInactive() {
                FieldJpaEntity entity = FieldJpaEntity.builder()
                                .farmId(farm1.getId())
                                .identification("F1")
                                .area(BigDecimal.TEN)
                                .soilType("S")
                                .active(false) // Soft deleted
                                .build();
                entity = entityManager.persistAndFlush(entity);
                entityManager.clear();

                Optional<Field> result = adapter.findById(entity.getId());

                assertThat(result).isEmpty();
        }

        @Test
        void should_findAll_byFarmId_paginated() {
                FieldJpaEntity entity1 = FieldJpaEntity.builder().farmId(farm1.getId()).identification("F1").area(BigDecimal.ONE)
                                .soilType("S").active(true).build();
                FieldJpaEntity entity2 = FieldJpaEntity.builder().farmId(farm1.getId()).identification("F2").area(BigDecimal.ONE)
                                .soilType("S").active(true).build();
                FieldJpaEntity entity3 = FieldJpaEntity.builder().farmId(farm2.getId()).identification("F3").area(BigDecimal.ONE)
                                .soilType("S").active(true).build();

                entityManager.persist(entity1);
                entityManager.persist(entity2);
                entityManager.persistAndFlush(entity3);

                PageQuery pageQuery = new PageQuery(0, 10, List.of());
                PageResult<Field> result = adapter.findAll(farm1.getId(), "user-test", pageQuery);

                assertThat(result.totalElements()).isEqualTo(2);
        }

        @Test
        void should_findAll_global_paginated() {
                FieldJpaEntity entity1 = FieldJpaEntity.builder().farmId(farm1.getId()).identification("F1").area(BigDecimal.ONE)
                                .soilType("S").active(true).build();
                FieldJpaEntity entity2 = FieldJpaEntity.builder().farmId(farm1.getId()).identification("F2").area(BigDecimal.ONE)
                                .soilType("S").active(true).build();
                FieldJpaEntity entity3 = FieldJpaEntity.builder().farmId(farm2.getId()).identification("F3").area(BigDecimal.ONE)
                                .soilType("S").active(true).build();

                entityManager.persist(entity1);
                entityManager.persist(entity2);
                entityManager.persistAndFlush(entity3);

                PageQuery pageQuery = new PageQuery(0, 10, List.of());
                PageResult<Field> result = adapter.findAll(null, "user-test", pageQuery);

                assertThat(result.totalElements()).isEqualTo(3);
        }

        @Test
        void should_findAll_global_unpaged() {
                // O assistente acha o talhão pelo nome listando todos, sem página.
                entityManager.persist(FieldJpaEntity.builder().farmId(farm1.getId()).identification("F1").area(BigDecimal.ONE)
                                .soilType("S").active(true).build());
                entityManager.persistAndFlush(FieldJpaEntity.builder().farmId(farm2.getId()).identification("F2")
                                .area(BigDecimal.ONE).soilType("S").active(true).build());

                PageResult<Field> result = adapter.findAll(null, "user-test", PageQuery.unpaged(List.of()));

                assertThat(result.content()).extracting(Field::getIdentification).containsExactlyInAnyOrder("F1", "F2");
        }

        @Test
        void should_findFieldByIdentification_caseInsensitive() {
                FieldJpaEntity entity = FieldJpaEntity.builder()
                                .farmId(farm1.getId())
                                .identification("Talhão de Soja")
                                .area(BigDecimal.TEN)
                                .soilType("S")
                                .active(true)
                                .build();
                entityManager.persistAndFlush(entity);

                // Test exact match
                Optional<Field> result1 = adapter.findFieldByIdentification("user-test", "Talhão de Soja");
                // Test partial match insensitive
                Optional<Field> result2 = adapter.findFieldByIdentification("user-test", "soja");
                // Test other user
                Optional<Field> result3 = adapter.findFieldByIdentification("other-user", "soja");

                assertThat(result1).isPresent();
                assertThat(result1.get().getIdentification()).isEqualTo("Talhão de Soja");
                assertThat(result2).isPresent();
                assertThat(result2.get().getIdentification()).isEqualTo("Talhão de Soja");
                assertThat(result3).isEmpty();
        }
}
