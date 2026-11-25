package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Tabela 'zarc_cycle_plans': um plano de plantio por safra, sem chave estrangeira (posse conferida na aplicação). */
@Entity
@Table(schema = "zarc", name = "zarc_cycle_plans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ZarcCyclePlanJpaEntity {

    @Id
    @Column(name = "cycle_id", nullable = false)
    private Long cycleId;

    @Column(name = "cultivar_cycle_code", nullable = false)
    private short cultivarCycleCode;

    @Column(name = "planned_planting_date", nullable = false)
    private LocalDate plannedPlantingDate;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by", length = 128)
    private String updatedBy;
}
