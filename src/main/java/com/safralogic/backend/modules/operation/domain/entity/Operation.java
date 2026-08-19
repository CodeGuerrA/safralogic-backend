package com.safralogic.backend.modules.operation.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.safralogic.backend.modules.operation.domain.dto.request.UpdateOperationDomainRequest;
import com.safralogic.backend.modules.operation.application.exception.OperationBusinessException;
import com.safralogic.backend.modules.operation.domain.enums.OperationErrorCode;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;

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

    private Long visitaVinculada;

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

    @Builder.Default
    private boolean active = true;

    private LocalDateTime deactivatedAt;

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

    public void update(UpdateOperationDomainRequest request) {
        this.fieldId = request.fieldId();
        this.type = request.type();
        this.cycleId = request.cycleId();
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
        if (this.status == OperationStatus.COMPLETED) {
            throw new OperationBusinessException(
                    OperationErrorCode.OPERATION_ALREADY_COMPLETED,
                    "Operação já finalizada não pode ser reagendada.", this.id);
        }
        this.date = newDate;
        this.time = newTime;
    }

    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }
}
