package com.safralogic.backend.modules.field.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.infrastructure.exception.FieldPersistenceException;
import com.safralogic.backend.modules.field.infrastructure.repository.FieldRepository;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;

@DataJpaTest
@Import({ FieldPersistenceAdapter.class, FieldPersistenceMapperImpl.class })
class FieldPersistenceAdapterTest {

    @Autowired
    private FieldPersistenceAdapter adapter;

    @Autowired
    private FieldRepository repository;

    @BeforeEach
    void setup() {
        repository.deleteAll();
    }

    @Test
    void should_save_newField() {
        Field field = Field.builder()
                .farmId(1L)
                .identification("Gleba Nova")
                .area(new BigDecimal("100.5"))
                .soilType("Argiloso")
                .active(true)
                .build();

        Field savedField = adapter.save(field);

        assertThat(savedField.getId()).isNotNull();
        assertThat(savedField.getIdentification()).isEqualTo("Gleba Nova");

        Optional<FieldJpaEntity> entity = repository.findById(savedField.getId());
        assertThat(entity).isPresent();
    }

    @Test
    void should_update_existingField() {
        Field fieldToUpdate = Field.builder()
                .farmId(100L)
                .identification("T1 Alterado")
                .area(BigDecimal.TEN)
                .soilType("A")
                .active(true)
                .build();

        Field saved = adapter.save(fieldToUpdate);

        saved.setIdentification("T2 Novo");
        Field updated = adapter.update(saved);

        assertThat(updated.getIdentification()).isEqualTo("T2 Novo");
        assertThat(updated.getId()).isEqualTo(saved.getId());
    }

    @Test
    void should_throwPersistenceException_on_error() {
        // ID not null mas não existe -> pode dar erro ou JPA faz insert dependendo.
        // Para forçar falha no JPA com save, usamos dados inválidos que quebram as
        // constraints:
        Field invalidField = Field.builder().farmId(null).identification("Test").build();

        assertThrows(FieldPersistenceException.class, () -> adapter.save(invalidField));
    }
}
