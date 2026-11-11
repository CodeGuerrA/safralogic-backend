package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;

class OperationAreaPolicyTest {

    private final Field field = Field.builder().id(1L).identification("A1").area(new BigDecimal("10.00")).build();

    @Test
    void areaEqualToTheFieldAreaIsAccepted() {
        assertThatCode(() -> OperationAreaPolicy.requireWithin(new BigDecimal("10.00"), field, null))
                .doesNotThrowAnyException();
    }

    @Test
    void areaAboveTheFieldAreaIsRefusedAndNamesTheField() {
        assertThatThrownBy(() -> OperationAreaPolicy.requireWithin(new BigDecimal("10.01"), field, 7L))
                .isInstanceOfSatisfying(OperationBusinessException.class, e -> {
                    assertThat(e.getOperationErrorCode()).isEqualTo(OperationErrorCode.OPERATION_INVALID_AREA);
                    assertThat(e.getMessage()).contains("A1");
                });
    }
}
