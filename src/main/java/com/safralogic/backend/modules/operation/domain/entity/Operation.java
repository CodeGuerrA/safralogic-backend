package com.safralogic.backend.modules.operation.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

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
        this.cost = request.cost();

        // Garante a integridade limpando campos que não pertencem ao novo tipo (se
        // mudar)
        this.sanitizeFieldsByType();
    }

    public void complete() {
        this.status = OperationStatus.COMPLETED;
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

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }
}
