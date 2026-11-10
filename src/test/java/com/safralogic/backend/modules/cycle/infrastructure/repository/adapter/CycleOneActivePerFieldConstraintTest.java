package com.safralogic.backend.modules.cycle.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.LocalDate;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleErrorCode;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.cycle.infrastructure.repository.CycleRepository;
import com.safralogic.backend.modules.cycle.infrastructure.repository.entity.CycleJpaEntity;
import com.safralogic.backend.modules.cycle.infrastructure.repository.mapper.CyclePersistenceMapper;

/**
 * Duas criações simultâneas passam juntas pela conferência "já existe safra ativa?" do serviço.
 * Quem barra a segunda é o índice único parcial do banco (docs/sql/2026-11-cycle-one-active-per-field.sql);
 * o adaptador tem de devolver essa violação como o mesmo 409 da conferência, e não como erro interno.
 */
class CycleOneActivePerFieldConstraintTest {

    private final CycleRepository repository = mock(CycleRepository.class);
    private final CyclePersistenceMapper mapper = mock(CyclePersistenceMapper.class);
    private final CyclePersistenceAdapter adapter = new CyclePersistenceAdapter(repository, mapper);

    private final Cycle cycle = Cycle.builder().fieldId(7L).name("Safra").culture("Soja")
            .startDate(LocalDate.of(2026, 10, 1)).status(CycleStatus.ACTIVE).createdBy("ana").build();

    @Test
    void should_answerConflict_when_databaseRefusesSecondActiveCycleOfTheField() {
        when(mapper.toJpaEntity(cycle)).thenReturn(new CycleJpaEntity());
        when(repository.saveAndFlush(any())).thenThrow(violationOf("uk_cycles_one_active_per_field"));

        CycleBusinessException error = catchThrowableOfType(CycleBusinessException.class, () -> adapter.save(cycle));

        assertThat(error.getCycleErrorCode()).isEqualTo(CycleErrorCode.CYCLE_ACTIVE_ALREADY_EXISTS);
        assertThat(error.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void should_keepInternalError_when_anotherConstraintIsViolated() {
        when(mapper.toJpaEntity(cycle)).thenReturn(new CycleJpaEntity());
        when(repository.saveAndFlush(any())).thenThrow(violationOf("fk_cycles_field"));

        CycleBusinessException error = catchThrowableOfType(CycleBusinessException.class, () -> adapter.save(cycle));

        assertThat(error.getCycleErrorCode()).isEqualTo(CycleErrorCode.CYCLE_CREATE_FAILED);
    }

    private static DataIntegrityViolationException violationOf(String constraintName) {
        return new DataIntegrityViolationException("violação",
                new ConstraintViolationException("violação", new SQLException("23505"), constraintName));
    }
}
