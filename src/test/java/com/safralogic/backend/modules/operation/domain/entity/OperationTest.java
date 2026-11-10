package com.safralogic.backend.modules.operation.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

class OperationTest {

    @Test
    void cycleId_should_be_Long() {
        Operation op = Operation.builder()
                .fieldId(1L)
                .cycleId(42L)
                .build();

        assertThat(op.getCycleId()).isEqualTo(42L);
        assertThat(op.getCycleId()).isInstanceOf(Long.class);
    }


    @Test
    void should_CleanHarvestingFields_when_TypeIsPlanting() {
        // Arrange
        Operation operation = Operation.builder()
                .type(OperationType.PLANTING)
                .productDescription("Semente")
                .cropVariety("Soja") // Deve ser limpo
                .build();

        // Act
        operation.sanitizeFieldsByType();

        // Assert
        /**
         * Simulação de validação de negócio: Plantio não pode ter cultura de colheita.
         */
        assertThat(operation.getProductDescription()).isNotNull();
        assertThat(operation.getCropVariety()).isNull();
    }

    @Test
    void should_CleanPlantingFields_when_TypeIsHarvesting() {
        // Arrange
        Operation operation = Operation.builder()
                .type(OperationType.HARVESTING)
                .cropVariety("Soja")
                .productDescription("Semente") // Deve ser limpo
                .build();

        // Act
        operation.sanitizeFieldsByType();

        // Assert
        /**
         * Simulação de validação de negócio: Colheita não possui descrição de produto.
         */
        assertThat(operation.getCropVariety()).isNotNull();
        assertThat(operation.getProductDescription()).isNull();
    }

    /*
     * Operação concluída registra o que JÁ aconteceu no campo. Mover a data
     * depois disso reescreveria o histórico -- e o histórico é o que alimenta
     * relatório e rastreabilidade. Quem errou a data de uma operação concluída
     * edita a operação; remarcar é para o que ainda vai acontecer.
     */
    @Test
    void reschedule_pendingOperation_alteraDataEHora() {
        Operation operation = Operation.builder()
                .status(OperationStatus.PENDING)
                .date(LocalDate.of(2026, 8, 12))
                .time(LocalTime.of(8, 0))
                .build();

        operation.reschedule(LocalDate.of(2026, 8, 20), LocalTime.of(14, 30));

        assertThat(operation.getDate()).isEqualTo(LocalDate.of(2026, 8, 20));
        assertThat(operation.getTime()).isEqualTo(LocalTime.of(14, 30));
    }

    @Test
    void reschedule_completedOperation_lancaBusinessException() {
        Operation operation = Operation.builder()
                .status(OperationStatus.COMPLETED)
                .date(LocalDate.of(2026, 8, 12))
                .time(LocalTime.of(8, 0))
                .build();

        assertThatThrownBy(
                () -> operation.reschedule(LocalDate.of(2026, 8, 20), LocalTime.of(14, 30)))
                .isInstanceOf(OperationBusinessException.class);
    }

    @Test
    void reschedule_completedOperation_naoAlteraNadaAoRecusar() {
        // Recusar tem de deixar a operação intacta: mudar a data e só depois
        // falhar deixaria o objeto num estado que o banco não tem.
        Operation operation = Operation.builder()
                .status(OperationStatus.COMPLETED)
                .date(LocalDate.of(2026, 8, 12))
                .time(LocalTime.of(8, 0))
                .build();

        assertThatThrownBy(
                () -> operation.reschedule(LocalDate.of(2026, 8, 20), LocalTime.of(14, 30)))
                .isInstanceOf(OperationBusinessException.class);

        assertThat(operation.getDate()).isEqualTo(LocalDate.of(2026, 8, 12));
        assertThat(operation.getTime()).isEqualTo(LocalTime.of(8, 0));
    }

    private static UpdateOperationDomainRequest editarParaColheitaEm(LocalDate data) {
        return new UpdateOperationDomainRequest(1L, 10L, null, OperationType.HARVESTING, data,
                LocalTime.of(7, 0), new BigDecimal("5"), null, null, null, null, null, null, null, null,
                "user-1");
    }

    @Test
    void update_completedOperation_lancaBusinessExceptionSemAlterarNada() {
        // Finalizada registra o que já aconteceu no campo: para corrigir, reabre antes.
        Operation operation = Operation.builder()
                .status(OperationStatus.COMPLETED)
                .type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 8, 12))
                .build();

        assertThatThrownBy(() -> operation.update(editarParaColheitaEm(LocalDate.of(2026, 9, 1))))
                .isInstanceOfSatisfying(OperationBusinessException.class,
                        e -> assertThat(e.getOperationErrorCode())
                                .isEqualTo(OperationErrorCode.OPERATION_ALREADY_COMPLETED));

        assertThat(operation.getType()).isEqualTo(OperationType.PLANTING);
        assertThat(operation.getDate()).isEqualTo(LocalDate.of(2026, 8, 12));
    }

    @Test
    void update_pendingOperation_alteraOsDados() {
        Operation operation = Operation.builder()
                .status(OperationStatus.PENDING)
                .type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 8, 12))
                .build();

        operation.update(editarParaColheitaEm(LocalDate.of(2026, 9, 1)));

        assertThat(operation.getType()).isEqualTo(OperationType.HARVESTING);
        assertThat(operation.getDate()).isEqualTo(LocalDate.of(2026, 9, 1));
    }

    @Test
    void update_pendingOperation_mantemTalhaoESafraDeOrigem() {
        // A edição não move a operação: o web reenvia o cycleId da safra ativa, que pode ser outra.
        Operation operation = Operation.builder()
                .status(OperationStatus.PENDING)
                .fieldId(1L)
                .cycleId(5L)
                .type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 8, 12))
                .build();

        operation.update(new UpdateOperationDomainRequest(1L, 2L, null, OperationType.PLANTING,
                LocalDate.of(2026, 9, 1), LocalTime.of(7, 0), new BigDecimal("5"), null, null, null, null, null,
                null, null, null, "user-1"));

        assertThat(operation.getFieldId()).isEqualTo(1L);
        assertThat(operation.getCycleId()).isEqualTo(5L);
        assertThat(operation.getDate()).isEqualTo(LocalDate.of(2026, 9, 1));
    }

    @Test
    void reopen_completedOperation_voltaParaPendente() {
        Operation operation = Operation.builder().status(OperationStatus.COMPLETED).build();

        operation.reopen();

        assertThat(operation.getStatus()).isEqualTo(OperationStatus.PENDING);
    }

    @Test
    void reopen_pendingOperation_lancaBusinessException() {
        Operation operation = Operation.builder().status(OperationStatus.PENDING).build();

        assertThatThrownBy(operation::reopen)
                .isInstanceOfSatisfying(OperationBusinessException.class,
                        e -> assertThat(e.getOperationErrorCode())
                                .isEqualTo(OperationErrorCode.OPERATION_NOT_COMPLETED));
        assertThat(operation.getStatus()).isEqualTo(OperationStatus.PENDING);
    }
}
