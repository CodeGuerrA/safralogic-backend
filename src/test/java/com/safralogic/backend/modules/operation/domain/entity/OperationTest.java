package com.safralogic.backend.modules.operation.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;

class OperationTest {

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
    void reschedule_completedOperation_throwsStateException() {
        Operation operation = Operation.builder()
                .status(OperationStatus.COMPLETED)
                .date(LocalDate.of(2026, 8, 12))
                .time(LocalTime.of(8, 0))
                .build();

        assertThatThrownBy(
                () -> operation.reschedule(LocalDate.of(2026, 8, 20), LocalTime.of(14, 30)))
                .isInstanceOf(OperationStateException.class);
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
                .isInstanceOf(OperationStateException.class);

        assertThat(operation.getDate()).isEqualTo(LocalDate.of(2026, 8, 12));
        assertThat(operation.getTime()).isEqualTo(LocalTime.of(8, 0));
    }

    private static UpdateOperationDomainRequest editarParaColheitaEm(LocalDate data) {
        return new UpdateOperationDomainRequest(1L, 10L, null, OperationType.HARVESTING, data,
                LocalTime.of(7, 0), new BigDecimal("5"), null, null, null, null, null, null, null, null,
                "user-1", null, false);
    }

    @Test
    void update_completedOperation_throwsStateExceptionWithoutChangingAnything() {
        // Finalizada registra o que já aconteceu no campo: para corrigir, reabre antes.
        Operation operation = Operation.builder()
                .status(OperationStatus.COMPLETED)
                .type(OperationType.PLANTING)
                .date(LocalDate.of(2026, 8, 12))
                .build();

        assertThatThrownBy(() -> operation.update(editarParaColheitaEm(LocalDate.of(2026, 9, 1))))
                .isInstanceOfSatisfying(OperationStateException.class,
                        e -> assertThat(e.getErrorCode())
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
    void update_pendingOperation_keepsFieldAndOriginCycle() {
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
                null, null, null, "user-1", null, false));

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
    void reopen_pendingOperation_throwsStateException() {
        Operation operation = Operation.builder().status(OperationStatus.PENDING).build();

        assertThatThrownBy(operation::reopen)
                .isInstanceOfSatisfying(OperationStateException.class,
                        e -> assertThat(e.getErrorCode())
                                .isEqualTo(OperationErrorCode.OPERATION_NOT_COMPLETED));
        assertThat(operation.getStatus()).isEqualTo(OperationStatus.PENDING);
    }

    @Test
    void update_pendingOperation_copiesTheCost() {
        // O custo vale para todo tipo de operação: é o valor da nota fiscal do serviço ou do insumo.
        Operation operation = Operation.builder().status(OperationStatus.PENDING).type(OperationType.PLANTING)
                .cost(new BigDecimal("100.00")).build();

        operation.update(new UpdateOperationDomainRequest(1L, 1L, null, OperationType.SPRAYING,
                LocalDate.of(2026, 9, 1), LocalTime.of(7, 0), new BigDecimal("5"), null, null, "Fungicida",
                "1 L/ha", null, null, null, null, "user-1", new BigDecimal("1533.95"), false));

        assertThat(operation.getCost()).isEqualByComparingTo("1533.95");
    }

    @Test
    void sanitizeFieldsByType_keepsTheCostOnEveryType() {
        Operation harvest = Operation.builder().type(OperationType.HARVESTING).cost(new BigDecimal("80")).build();
        Operation spraying = Operation.builder().type(OperationType.SPRAYING).cost(new BigDecimal("90")).build();

        harvest.sanitizeFieldsByType();
        spraying.sanitizeFieldsByType();

        assertThat(harvest.getCost()).isEqualByComparingTo("80");
        assertThat(spraying.getCost()).isEqualByComparingTo("90");
    }

    @Test
    void complete_withNotes_completesAndKeepsTrimmedNotes() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();

        operation.complete("  Feito  ");

        assertThat(operation.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(operation.getCompletionNotes()).isEqualTo("Feito");
    }

    @Test
    void complete_withBlankNotes_refusesAndStaysPending() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();

        assertThatThrownBy(() -> operation.complete(" \n ")).isInstanceOf(OperationStateException.class);
        assertThat(operation.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(operation.getCompletionNotes()).isNull();
    }

    @Test
    void complete_withNullNotes_completesWithoutNotes_forTheOldClient() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();

        assertThat(operation.complete(null)).isEqualTo(Operation.CompletionOutcome.COMPLETED);

        assertThat(operation.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(operation.getCompletionNotes()).isNull();
    }

    @Test
    void complete_reopenedOperationWithoutNotes_clearsTheOldNotes() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.PENDING).build();
        operation.complete("2 L/ha");
        operation.reopen();

        operation.complete(null);

        assertThat(operation.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(operation.getCompletionNotes()).isNull();
    }

    @Test
    void complete_alreadyCompleted_isUnchangedForNoNotesOrTheSameNotes_conflictForOtherNotes() {
        Operation operation = Operation.builder().id(1L).status(OperationStatus.COMPLETED)
                .completionNotes("Original").build();

        assertThat(operation.complete(null)).isEqualTo(Operation.CompletionOutcome.UNCHANGED);
        assertThat(operation.complete("  Original ")).isEqualTo(Operation.CompletionOutcome.UNCHANGED);
        assertThat(operation.complete("Outro")).isEqualTo(Operation.CompletionOutcome.NOTES_CONFLICT);
        assertThat(operation.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(operation.getCompletionNotes()).isEqualTo("Original");
    }

    @Test
    void update_costAbsent_keepsTheCost_nullClears_valueReplaces() {
        Operation operation = Operation.builder().status(OperationStatus.PENDING).type(OperationType.SPRAYING)
                .cost(new BigDecimal("100.00")).build();

        operation.update(updateWithCost(null, false));
        assertThat(operation.getCost()).isEqualByComparingTo("100.00");

        operation.update(updateWithCost(new BigDecimal("250.50"), false));
        assertThat(operation.getCost()).isEqualByComparingTo("250.50");

        operation.update(updateWithCost(null, true));
        assertThat(operation.getCost()).isNull();
    }

    private UpdateOperationDomainRequest updateWithCost(BigDecimal cost, boolean clearCost) {
        return new UpdateOperationDomainRequest(1L, 1L, null, OperationType.SPRAYING, LocalDate.of(2026, 9, 1),
                LocalTime.of(7, 0), new BigDecimal("5"), null, null, "Fungicida", "1 L/ha", null, null, null, null,
                "user-1", cost, clearCost);
    }

    private static Operation completedWithCost(BigDecimal cost) {
        return Operation.builder().id(5L).type(OperationType.SPRAYING).status(OperationStatus.COMPLETED)
                .completionNotes("Aplicado").productDescription("Fungicida").cost(cost).build();
    }

    @Test
    void changeCost_onACompletedOperation_changesOnlyTheCost() {
        Operation operation = completedWithCost(null);

        operation.changeCost(new BigDecimal("1533.95"));

        assertThat(operation.getCost()).isEqualByComparingTo("1533.95");
        assertThat(operation.getStatus()).isEqualTo(OperationStatus.COMPLETED);
        assertThat(operation.getCompletionNotes()).isEqualTo("Aplicado");
        assertThat(operation.getProductDescription()).isEqualTo("Fungicida");
    }

    @Test
    void changeCost_onAPendingOperation_works() {
        Operation operation = Operation.builder().id(6L).type(OperationType.PLANTING).build();

        operation.changeCost(new BigDecimal("10.00"));

        assertThat(operation.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(operation.getCost()).isEqualByComparingTo("10.00");
    }

    @Test
    void isValidCost_hasASingleRule_nonNegative_upTo10IntegerDigits_and2Decimals() {
        assertThat(Operation.isValidCost(new BigDecimal("0"))).isTrue();
        assertThat(Operation.isValidCost(new BigDecimal("9999999999.99"))).isTrue();
        assertThat(Operation.isValidCost(new BigDecimal("10.500"))).isTrue();
        assertThat(Operation.isValidCost(new BigDecimal("12345678901"))).isFalse();
        assertThat(Operation.isValidCost(new BigDecimal("10.123"))).isFalse();
        assertThat(Operation.isValidCost(new BigDecimal("-1"))).isFalse();
        assertThat(Operation.isValidCost(null)).isFalse();
    }

    @Test
    void changeCost_withNull_clearsTheCost() {
        Operation operation = completedWithCost(new BigDecimal("99.90"));

        operation.changeCost(null);

        assertThat(operation.getCost()).isNull();
        assertThat(operation.getStatus()).isEqualTo(OperationStatus.COMPLETED);
    }

    @Test
    void changeCost_acceptsTheLimitsExactly() {
        Operation operation = completedWithCost(null);

        operation.changeCost(BigDecimal.ZERO);
        assertThat(operation.getCost()).isEqualByComparingTo("0");

        operation.changeCost(new BigDecimal("9999999999.99")); // 10 inteiros e 2 casas
        assertThat(operation.getCost()).isEqualByComparingTo("9999999999.99");

        operation.changeCost(new BigDecimal("12.500")); // zero à direita não é casa a mais
        assertThat(operation.getCost()).isEqualByComparingTo("12.5");
    }

    @Test
    void changeCost_refusesAnInvalidValueAndKeepsTheOldOne() {
        for (String invalid : new String[] { "-0.01", "10.001", "10000000000.00" }) {
            Operation operation = completedWithCost(new BigDecimal("50.00"));

            assertThatThrownBy(() -> operation.changeCost(new BigDecimal(invalid)))
                    .as("custo %s", invalid)
                    .isInstanceOfSatisfying(OperationStateException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(OperationErrorCode.OPERATION_INVALID_COST));
            assertThat(operation.getCost()).isEqualByComparingTo("50.00");
        }
    }
}
