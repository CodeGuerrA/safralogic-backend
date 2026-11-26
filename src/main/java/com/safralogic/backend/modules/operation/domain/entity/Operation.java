package com.safralogic.backend.modules.operation.domain.entity;


import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.domain.exception.OperationStateException;
import com.safralogic.backend.modules.operation.domain.model.ZarcPlantingProof;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Entidade de domínio para Operação.
 * Representa os agendamentos e registros de atividades nos talhões.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Operation {

    private static final int MAX_COST_DECIMALS = 2;
    private static final int MAX_COST_INTEGER_DIGITS = 10;

    private Long id;
    private Long fieldId;
    private OperationType type;

    private Long cycleId;

    @Builder.Default
    private OperationStatus status = OperationStatus.PENDING;

    private Long linkedVisitId;

    /** Usuário que criou. Escopo da deduplicação por {@code clientRequestId}; nulo nas operações antigas. */
    private String createdBy;

    /** Identificador de envio do cliente (app offline); nulo quando o cliente não manda. */
    private UUID clientRequestId;

    // Default Fields
    private LocalDate date;
    private LocalTime time;
    private BigDecimal area;
    private String equipment;
    private String operator;

    // Default specific Fields
    private String productDescription;
    private String dosage;

    // Harvesting specific Fields
    private String cropVariety;
    private BigDecimal estimatedYield;
    private BigDecimal grainMoisture;
    private String destination;

    /** Custo total em R$ (nota fiscal do serviço ou do insumo), para todo tipo; nulo quando não informado. */
    private BigDecimal cost;

    /** O que foi feito, escrito ao finalizar; fica no histórico mesmo depois de reabrir. Nulo na operação ainda não finalizada. */
    private String completionNotes;

    /**
     * O retrato do ZARC no plantio (só operação do tipo PLANTING): o veredito da data na janela do talhão. Nulo nos
     * outros tipos, no plantio antigo e quando o ZARC falhou na hora de gravar. A última avaliação vale.
     */
    private ZarcPlantingProof zarcProof;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime deactivatedAt;

    /** Datas de gravação, preenchidas pela persistência; nulas em operação antiga ainda sem preenchimento. */
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public boolean isFromField(Long fieldId) {
        return this.fieldId != null && this.fieldId.equals(fieldId);
    }

    /**
     * Valida formalmente a consistência do objeto mantendo
     * integridade se é Colheita vs Outros.
     *
     * NOTA: Essa operação de negócio zera campos incongruentes (KISS).
     */
    public void sanitizeFieldsByType() {
        if (OperationType.HARVESTING.equals(this.type)) {
            this.productDescription = null;
            this.dosage = null;
        } else {
            this.cropVariety = null;
            this.estimatedYield = null;
            this.grainMoisture = null;
            this.destination = null;
        }
    }

    /**
     * Altera os dados de uma operação ainda pendente.
     *
     * <p>
     * Recusa a finalizada pelo mesmo motivo do {@link #reschedule}: ela registra o
     * que já aconteceu no campo. Para corrigir, a pessoa reabre ({@link #reopen}),
     * edita e finaliza de novo. A regra fica aqui porque a tela e a ferramenta da
     * IA chegam à edição por caminhos diferentes.
     */
    public void update(UpdateOperationDomainRequest request) {
        rejectIfCompleted("Operação finalizada não pode ser editada; reabra antes de corrigir.");
        // fieldId e cycleId não mudam na edição: a operação fica no talhão e na safra em que nasceu.
        this.type = request.type();
        this.date = request.date();
        this.time = request.time();
        this.area = request.area();
        this.equipment = request.equipment();
        this.operator = request.operator();
        this.productDescription = request.productDescription();
        this.dosage = request.dosage();
        this.cropVariety = request.cropVariety();
        this.estimatedYield = request.estimatedYield();
        this.grainMoisture = request.grainMoisture();
        this.destination = request.destination();
        // Exceção consciente à regra "a edição substitui o objeto inteiro": o custo ausente MANTÉM o valor. O app do
        // celular não manda o campo no PUT (operation_draft.dart), e o web ainda não tem o campo; com a regra antiga,
        // editar qualquer outro dado zerava o custo lançado. Só o null explícito (clearCost) limpa; um valor troca.
        if (request.clearCost()) {
            this.cost = null;
        } else if (request.cost() != null) {
            this.cost = request.cost();
        }

        // Garante a integridade limpando campos que não pertencem ao novo tipo (se
        // mudar)
        this.sanitizeFieldsByType();
    }

    /**
     * A regra do custo, em um só lugar: não negativo, até 10 dígitos inteiros e 2 casas. Quem valida antes de chamar
     * {@link #changeCost} (a ferramenta da IA) usa esta mesma regra. {@code null} não é um valor de custo: "sem custo"
     * é decisão de quem chama.
     */
    public static boolean isValidCost(BigDecimal cost) {
        if (cost == null || cost.signum() < 0) {
            return false;
        }
        BigDecimal normalized = cost.stripTrailingZeros();
        return normalized.scale() <= MAX_COST_DECIMALS
                && normalized.precision() - normalized.scale() <= MAX_COST_INTEGER_DIGITS;
    }

    /**
     * Corrige só o custo, em operação pendente ou finalizada. O custo é dado financeiro, não o registro do que
     * aconteceu no campo; por isso, ao contrário de {@link #update}, não recusa a finalizada. Reabrir para corrigir
     * custo estornaria o estoque do insumo, e esta troca não toca em status nem em mais nada. {@code null} é "sem
     * custo". O limite é o da API (não negativo, até 10 dígitos inteiros e 2 casas); a entidade o confere com
     * {@link #isValidCost} porque a ferramenta da IA chega aqui sem passar pela validação do corpo HTTP.
     */
    public void changeCost(BigDecimal newCost) {
        if (newCost != null && !isValidCost(newCost)) {
            throw new OperationStateException(OperationErrorCode.OPERATION_INVALID_COST,
                    "Custo inválido: precisa ser 0 ou mais, com até 10 dígitos inteiros e 2 casas.", this.id);
        }
        this.cost = newCost;
    }

    /** Resultado de {@link #complete}: o serviço só traduz cada um (grava, responde 200 sem gravar, ou 409). */
    public enum CompletionOutcome {
        /** A operação passou a finalizada: é preciso gravar. */
        COMPLETED,
        /** Já estava finalizada com este relato (ou a retentativa veio sem relato): nada mudou, nada a gravar. */
        UNCHANGED,
        /** Já finalizada com outro relato: o histórico só muda depois de reabrir. */
        NOTES_CONFLICT
    }

    /**
     * Finaliza a operação. Fonte única da regra "já finalizada" para a finalização:
     * <ul>
     * <li>pendente com relato: finaliza e guarda o relato aparado (finalizar de novo uma reaberta substitui o
     * relato anterior);</li>
     * <li>pendente com {@code null} (cliente antigo, o app do celular ainda sem o passo do relato): finaliza e
     * limpa o relato, porque o antigo descreveria a finalização anterior como se fosse esta;</li>
     * <li>já finalizada, sem relato ou com o mesmo relato: {@link CompletionOutcome#UNCHANGED}, a retentativa do
     * app;</li>
     * <li>já finalizada com relato diferente: {@link CompletionOutcome#NOTES_CONFLICT}, sem alterar nada.</li>
     * </ul>
     * Relato só de espaços é recusado (o 400 da validação chega antes no web; aqui protege os outros caminhos).
     */
    public CompletionOutcome complete(String completionNotes) {
        String trimmed = completionNotes == null ? null : completionNotes.strip();
        if (trimmed != null && trimmed.isEmpty()) {
            throw new OperationStateException(
                    OperationErrorCode.OPERATION_COMPLETION_NOTES_REQUIRED,
                    "Informe o que foi feito para finalizar a operação.", this.id);
        }
        if (this.status == OperationStatus.COMPLETED) {
            return trimmed == null || trimmed.equals(this.completionNotes)
                    ? CompletionOutcome.UNCHANGED
                    : CompletionOutcome.NOTES_CONFLICT;
        }
        this.completionNotes = trimmed;
        this.status = OperationStatus.COMPLETED;
        return CompletionOutcome.COMPLETED;
    }

    /**
     * Move a operação para outra data/hora.
     *
     * <p>
     * Recusa operação já concluída: ela registra o que JÁ aconteceu no campo, e
     * mudar a data depois reescreveria o histórico que alimenta relatório e
     * rastreabilidade. Quem errou a data de uma concluída deve editá-la;
     * reagendar é para o que ainda vai acontecer.
     *
     * <p>
     * A regra vive aqui, e não no serviço, porque há mais de um caminho até o
     * reagendamento — o endpoint do calendário e a ferramenta da IA — e os dois
     * precisam responder igual.
     */
    public void reschedule(LocalDate newDate, LocalTime newTime) {
        rejectIfCompleted("Operação já finalizada não pode ser reagendada.");
        this.date = newDate;
        this.time = newTime;
    }

    /**
     * Volta uma operação finalizada para pendente, para que ela possa ser
     * corrigida e finalizada de novo. Só a finalizada se reabre.
     */
    public void reopen() {
        if (this.status != OperationStatus.COMPLETED) {
            throw new OperationStateException(
                    OperationErrorCode.OPERATION_NOT_COMPLETED,
                    "Só operação finalizada pode ser reaberta.", this.id);
        }
        this.status = OperationStatus.PENDING;
    }

    private void rejectIfCompleted(String message) {
        if (this.status == OperationStatus.COMPLETED) {
            throw new OperationStateException(
                    OperationErrorCode.OPERATION_ALREADY_COMPLETED, message, this.id);
        }
    }

    /** Guarda a última avaliação do ZARC; nulo apaga o retrato (outro tipo de operação, ou o ZARC indisponível). */
    public void recordZarcProof(ZarcPlantingProof proof) {
        this.zarcProof = proof;
    }

    /** O instante vem de quem chama (a aplicação, com o relógio injetado): a regra não lê o relógio. */
    public void deactivate(LocalDateTime at) {
        this.active = false;
        this.deactivatedAt = at;
    }
}
