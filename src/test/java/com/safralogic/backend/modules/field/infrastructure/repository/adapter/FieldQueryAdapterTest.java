package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;

@DataJpaTest
@Import({ FieldQueryAdapter.class, FieldPersistenceMapperImpl.class })
class FieldQueryAdapterTest {

    @Autowired
    private FieldQueryAdapter adapter;

    @Autowired
    private FieldRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @BeforeEach
    void setup() {
        repository.deleteAll();
    }

    @Test
    void should_findById_andReturnEmptyIfNotFound() {
        Optional<Field> result = adapter.findById(999L);
        assertThat(result).isEmpty();
    }

    @Test
    void should_findById_andReturnField() {
        FieldJpaEntity entity = FieldJpaEntity.builder()
                .farmId(1L)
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
                .farmId(1L)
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
    void should_findAllByFarmId_paginated() {
        FieldJpaEntity entity1 = FieldJpaEntity.builder().farmId(1L).identification("F1").area(BigDecimal.ONE)
                .soilType("S").active(true).build();
        FieldJpaEntity entity2 = FieldJpaEntity.builder().farmId(1L).identification("F2").area(BigDecimal.ONE)
                .soilType("S").active(true).build();
        FieldJpaEntity entity3 = FieldJpaEntity.builder().farmId(2L).identification("F3").area(BigDecimal.ONE)
                .soilType("S").active(true).build();

        entityManager.persist(entity1);
        entityManager.persist(entity2);
        entityManager.persistAndFlush(entity3);

        PageRequest pageRequest = PageRequest.of(0, 10);
        Page<Field> result = adapter.findAllByFarmId(1L, pageRequest);

        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void should_findByIdAndFarmId() {
        FieldJpaEntity entity = FieldJpaEntity.builder()
                .farmId(1L)
                .identification("F1")
                .area(BigDecimal.TEN)
                .soilType("S")
                .active(true)
                .build();
        entity = entityManager.persistAndFlush(entity);

        Optional<Field> result1 = adapter.findByIdAndFarmId(entity.getId(), 1L);
        Optional<Field> result2 = adapter.findByIdAndFarmId(entity.getId(), 2L);

        assertThat(result1).isPresent();
        assertThat(result2).isEmpty();
    }
}
