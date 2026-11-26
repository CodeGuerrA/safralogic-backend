package com.safralogic.backend.modules.operation.infrastructure.repository.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.field.domain.dto.response.FieldContext;
import com.safralogic.backend.modules.operation.domain.dto.response.OperationResponseDetails;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

/** O histórico que a IA lê traz a hora e a situação de cada operação, não só o dia. */
class OperationDetailsMapperTest {

    private final OperationDetailsMapper mapper = new OperationDetailsMapperImpl();

    private static final FieldContext FIELD = new FieldContext(7L, "Norte", 3L, "Fazenda Sol", "Sorriso", "MT",
            "Ana", "kc-ana");

    private static OperationJpaEntity operation(OperationStatus status, LocalTime time) {
        return OperationJpaEntity.builder().fieldId(7L).type(OperationType.SPRAYING)
                .date(LocalDate.of(2026, 3, 21)).time(time).status(status).build();
    }

    @Test
    void toDetails_pendingOperation_carriesTheTimeAndTheSituationLabel() {
        OperationResponseDetails details = mapper.toDetails(operation(OperationStatus.PENDING, LocalTime.of(7, 30)), FIELD);

        assertThat(details.time()).isEqualTo(LocalTime.of(7, 30));
        assertThat(details.status()).isEqualTo("Pendente");
    }

    @Test
    void toDetails_completedOperation_saysConcluida() {
        OperationResponseDetails details = mapper.toDetails(operation(OperationStatus.COMPLETED, LocalTime.of(16, 0)), FIELD);

        assertThat(details.status()).isEqualTo("Concluída");
    }

    @Test
    void toDetails_operationWithoutTime_keepsItNull() {
        OperationResponseDetails details = mapper.toDetails(operation(OperationStatus.PENDING, null), FIELD);

        assertThat(details.time()).isNull();
        assertThat(details.date()).isEqualTo(LocalDate.of(2026, 3, 21));
        assertThat(details.fieldName()).isEqualTo("Norte");
    }
}
