package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.model.ZarcPlantingProof;
import com.safralogic.backend.modules.zarc.application.facade.PlantingEvaluator;
import com.safralogic.backend.modules.zarc.domain.dto.PlantingEvaluation;
import com.safralogic.backend.modules.zarc.domain.enums.PlantingEvaluationStatus;

class PlantingProofRecorderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 11, 25);

    private final PlantingEvaluator evaluator = mock(PlantingEvaluator.class);
    private final PlantingProofRecorder recorder = new PlantingProofRecorder(evaluator,
            java.time.Clock.fixed(java.time.Instant.parse("2026-11-17T15:00:00Z"), java.time.ZoneId.of("America/Sao_Paulo")));

    private static Operation operation(OperationType type) {
        return Operation.builder().id(3L).fieldId(7L).type(type).date(DATE).build();
    }

    @Test
    @DisplayName("Plantio: grava o retrato com o veredito, o decêndio, o risco, a portaria e o NM")
    void stamp_planting_gravaProofComVerdict() {
        when(evaluator.evaluate(7L, "user-a", DATE)).thenReturn(new PlantingEvaluation(
                PlantingEvaluationStatus.OUT_OF_WINDOW, DATE, 33, 0, "Port.398_de_11-11-2026", "2026/2027", 20,
                "SEQUEIRO", 2, false, null));
        Operation operation = operation(OperationType.PLANTING);

        recorder.stamp(operation, "user-a");

        ZarcPlantingProof proof = operation.getZarcProof();
        assertThat(proof.status()).isEqualTo("OUT_OF_WINDOW");
        assertThat(proof.decendio()).isEqualTo(33);
        assertThat(proof.riskPercent()).isZero();
        assertThat(proof.ordinance()).isEqualTo("Port.398_de_11-11-2026");
        assertThat(proof.safra()).isEqualTo("2026/2027");
        assertThat(proof.cultivarCycleCode()).isEqualTo(20);
        assertThat(proof.managementLevel()).isEqualTo(2);
        assertThat(proof.evaluatedAt()).isNotNull();
        assertThat(proof.isOutOfWindow()).isTrue();
    }

    @Test
    @DisplayName("Sem plano na safra: o retrato guarda PLAN_MISSING, sem decêndio nem risco")
    void stamp_semPlan_gravaProofPlanMissing() {
        when(evaluator.evaluate(7L, "user-a", DATE)).thenReturn(PlantingEvaluation.planMissing(DATE));
        Operation operation = operation(OperationType.PLANTING);

        recorder.stamp(operation, "user-a");

        assertThat(operation.getZarcProof().status()).isEqualTo("PLAN_MISSING");
        assertThat(operation.getZarcProof().decendio()).isNull();
        assertThat(operation.getZarcProof().isOutOfWindow()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = OperationType.class, names = "PLANTING", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Outro tipo de operação: o ZARC nem é chamado e fica sem retrato")
    void stamp_otherTypes_naoChamaOEvaluator(OperationType type) {
        Operation operation = operation(type);

        recorder.stamp(operation, "user-a");

        verifyNoInteractions(evaluator);
        assertThat(operation.getZarcProof()).isNull();
    }

    @Test
    @DisplayName("O ZARC falhou: não propaga, o retrato fica nulo (nunca um retrato velho de outra data)")
    void stamp_evaluatorFails_deixaOProofNulo() {
        Operation operation = operation(OperationType.PLANTING);
        operation.recordZarcProof(new ZarcPlantingProof("IN_WINDOW", 29, 30, "Port", "2026/2027", 20, 1,
                DATE.atStartOfDay()));
        when(evaluator.evaluate(anyLong(), anyString(), any())).thenThrow(new IllegalStateException("tábua fora do ar"));

        recorder.stamp(operation, "user-a");

        assertThat(operation.getZarcProof()).isNull();
        verify(evaluator).evaluate(7L, "user-a", DATE);
    }

    @Test
    @DisplayName("Operação que deixou de ser plantio perde o retrato antigo")
    void stamp_noLongerPlanting_removeOProofAntigo() {
        Operation operation = operation(OperationType.SPRAYING);
        operation.recordZarcProof(new ZarcPlantingProof("IN_WINDOW", 29, 30, "Port", "2026/2027", 20, 1,
                DATE.atStartOfDay()));

        recorder.stamp(operation, "user-a");

        assertThat(operation.getZarcProof()).isNull();
    }

    @Test
    @DisplayName("prepare: plantio calcula o retrato sem tocar em operação nenhuma")
    void prepare_planting_calculaOProof() {
        when(evaluator.evaluate(7L, "user-a", DATE)).thenReturn(PlantingEvaluation.planMissing(DATE));

        PlantingProofRecorder.PreparedProof prepared = recorder.prepare(7L, OperationType.PLANTING, DATE, "user-a");

        assertThat(prepared.proof().status()).isEqualTo("PLAN_MISSING");
        assertThat(prepared.fieldId()).isEqualTo(7L);
        assertThat(prepared.date()).isEqualTo(DATE);
    }

    @Test
    @DisplayName("prepare: não é plantio ou a data é nula: o ZARC nem é chamado")
    void prepare_naoEPlantioOuSemData_semChamarOZarc() {
        assertThat(recorder.prepare(7L, OperationType.SPRAYING, DATE, "user-a").proof()).isNull();
        assertThat(recorder.prepare(7L, OperationType.PLANTING, null, "user-a").proof()).isNull();

        verifyNoInteractions(evaluator);
    }

    @Test
    @DisplayName("prepare: o ZARC falhou: não propaga, o retrato sai nulo")
    void prepare_evaluatorFails_proofNulo() {
        when(evaluator.evaluate(anyLong(), anyString(), any())).thenThrow(new IllegalStateException("fora do ar"));

        assertThat(recorder.prepare(7L, OperationType.PLANTING, DATE, "user-a").proof()).isNull();
    }

    @Test
    @DisplayName("apply: mesmo talhão, tipo e data do cálculo: grava o retrato")
    void apply_mesmosValores_gravaOProof() {
        when(evaluator.evaluate(7L, "user-a", DATE)).thenReturn(PlantingEvaluation.planMissing(DATE));
        PlantingProofRecorder.PreparedProof prepared = recorder.prepare(7L, OperationType.PLANTING, DATE, "user-a");
        Operation operation = operation(OperationType.PLANTING);

        recorder.apply(operation, prepared);

        assertThat(operation.getZarcProof()).isSameAs(prepared.proof());
    }

    @Test
    @DisplayName("apply: a data mudou depois do cálculo (corrida): grava nulo, nunca o retrato de outra data")
    void apply_dataMudou_gravaNulo() {
        when(evaluator.evaluate(7L, "user-a", DATE)).thenReturn(PlantingEvaluation.planMissing(DATE));
        PlantingProofRecorder.PreparedProof prepared = recorder.prepare(7L, OperationType.PLANTING, DATE, "user-a");
        Operation operation = Operation.builder().id(3L).fieldId(7L).type(OperationType.PLANTING)
                .date(DATE.plusDays(3)).build();
        operation.recordZarcProof(prepared.proof());

        recorder.apply(operation, prepared);

        assertThat(operation.getZarcProof()).isNull();
    }

    @Test
    @DisplayName("apply: o tipo mudou ou não há retrato calculado: grava nulo")
    void apply_tipoMudouOuSemCalculo_gravaNulo() {
        when(evaluator.evaluate(7L, "user-a", DATE)).thenReturn(PlantingEvaluation.planMissing(DATE));
        PlantingProofRecorder.PreparedProof prepared = recorder.prepare(7L, OperationType.PLANTING, DATE, "user-a");
        Operation retyped = operation(OperationType.SPRAYING);
        Operation never = operation(OperationType.PLANTING);
        never.recordZarcProof(prepared.proof());

        recorder.apply(retyped, prepared);
        recorder.apply(never, null);

        assertThat(retyped.getZarcProof()).isNull();
        assertThat(never.getZarcProof()).isNull();
    }

    @Test
    @DisplayName("apply: operação que não é plantio recebe nulo, como no cálculo")
    void apply_naoEPlantio_gravaNulo() {
        Operation operation = operation(OperationType.SPRAYING);

        recorder.apply(operation, recorder.prepare(7L, OperationType.SPRAYING, DATE, "user-a"));

        assertThat(operation.getZarcProof()).isNull();
    }
}
