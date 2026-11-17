package com.safralogic.backend.modules.operation.infrastructure.repository.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** As colunas zarc_* da tabela 'operations': o retrato do ZARC no plantio. Todas anuláveis, sem DEFAULT. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OperationZarcProofEmbeddable {

    @Column(name = "zarc_status", length = 20)
    private String status;

    @Column(name = "zarc_decendio")
    private Short decendio;

    @Column(name = "zarc_risk_percent")
    private Short riskPercent;

    @Column(name = "zarc_ordinance", length = 100)
    private String ordinance;

    @Column(name = "zarc_safra", length = 20)
    private String safra;

    @Column(name = "zarc_cultivar_cycle_code")
    private Short cultivarCycleCode;

    @Column(name = "zarc_management_level")
    private Short managementLevel;

    @Column(name = "zarc_evaluated_at")
    private LocalDateTime evaluatedAt;
}
