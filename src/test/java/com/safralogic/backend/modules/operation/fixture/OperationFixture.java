package com.safralogic.backend.modules.operation.fixture;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.operation.domain.dto.request.CreateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.repository.entity.OperationJpaEntity;

public class OperationFixture {

    public static Operation validPlantingOperation() {
        return Operation.builder()
                .id(1L)
                .fieldId(1L)
                .type(OperationType.PLANTING)
                .date(LocalDate.now())
                .time(LocalTime.of(8, 0))
                .area(new BigDecimal("150.0"))
                .equipment("Uniport 3030")
                .operator("João Silva")
                .productDescription("Semente Soy")
                .dosage("120 kg/ha")
                .build();
    }

    public static Operation validHarvestingOperation() {
        return Operation.builder()
                .id(2L)
                .fieldId(1L)
                .type(OperationType.HARVESTING)
                .date(LocalDate.now())
                .time(LocalTime.of(10, 0))
                .area(new BigDecimal("150.0"))
                .equipment("Colheitadeira")
                .operator("João Silva")
                .cropVariety("Soja")
                .estimatedYield(new BigDecimal("60.0"))
                .grainMoisture(new BigDecimal("13.5"))
                .destination("Silo")
                .build();
    }

    public static CreateOperationDomainRequest validCreatePlantingRequest() {
        return new CreateOperationDomainRequest(
                1L, null, OperationType.PLANTING, LocalDate.now(), LocalTime.of(8, 0),
                new BigDecimal("150.0"), "Uniport 3030", "João Silva",
                "Semente Soy", "120 kg/ha", null, null, null, null, "user-test");
    }

    public static OperationJpaEntity validJpaEntity() {
        return OperationJpaEntity.builder()
                .id(1L)
                .field(FieldJpaEntity.builder().id(1L).build())
                .type(OperationType.PLANTING)
                .date(LocalDate.now())
                .time(LocalTime.of(8, 0))
                .area(new BigDecimal("150.0"))
                .equipment("Uniport 3030")
                .operator("João Silva")
                .productDescription("Semente Soy")
                .dosage("120 kg/ha")
                .build();
    }
}
