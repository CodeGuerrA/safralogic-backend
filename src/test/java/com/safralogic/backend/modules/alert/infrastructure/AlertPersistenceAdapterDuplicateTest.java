package com.safralogic.backend.modules.alert.infrastructure;

import static com.safralogic.backend.modules.alert.AlertFixture.TODAY;
import static com.safralogic.backend.modules.alert.AlertFixture.operation;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import com.safralogic.backend.modules.alert.application.exception.AlertBusinessException;
import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.modules.alert.infrastructure.repository.AlertRepository;
import com.safralogic.backend.modules.alert.infrastructure.repository.adapter.AlertPersistenceAdapter;
import com.safralogic.backend.modules.alert.infrastructure.repository.entity.AlertJpaEntity;
import com.safralogic.backend.modules.alert.infrastructure.repository.mapper.AlertPersistenceMapperImpl;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

/**
 * Só a violação da chave única (dedupe) é "já avisado". Qualquer outra violação de integridade (coluna
 * obrigatória, tamanho) é erro de verdade e sobe: tratar tudo como duplicata esconderia alerta perdido.
 */
class AlertPersistenceAdapterDuplicateTest {

    private final AlertRepository repository = mock(AlertRepository.class);
    private final AlertPersistenceAdapter adapter = new AlertPersistenceAdapter(repository, new AlertPersistenceMapperImpl());
    private final Alert alert = Alert.overdueOperation(operation(1, OperationType.SPRAYING, TODAY.minusDays(2)), TODAY);

    @Test
    void uniqueViolationByConstraintName_isReportedAsDuplicate() {
        var cause = new ConstraintViolationException("dup", new SQLException("x", "23505"), "uk_alerts_user_dedupe_key");
        when(repository.saveAndFlush(any(AlertJpaEntity.class))).thenThrow(new DataIntegrityViolationException("dup", cause));

        assertThat(adapter.saveIfAbsent(alert)).isFalse();
    }

    @Test
    void uniqueViolationBySqlState23505_isReportedAsDuplicate() {
        when(repository.saveAndFlush(any(AlertJpaEntity.class)))
                .thenThrow(new DataIntegrityViolationException("dup", new SQLException("duplicate", "23505")));

        assertThat(adapter.saveIfAbsent(alert)).isFalse();
    }

    @Test
    void notNullViolation_isAnErrorNotADuplicate() {
        when(repository.saveAndFlush(any(AlertJpaEntity.class)))
                .thenThrow(new DataIntegrityViolationException("null", new SQLException("not null", "23502")));

        assertThatThrownBy(() -> adapter.saveIfAbsent(alert)).isInstanceOf(AlertBusinessException.class);
    }
}
