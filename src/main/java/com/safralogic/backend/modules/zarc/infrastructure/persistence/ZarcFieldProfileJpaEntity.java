package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Tabela 'zarc_field_profiles': um perfil por talhão. Sem chave estrangeira para o talhão, como no resto do
 * sistema entre módulos; a posse é conferida na aplicação antes de gravar.
 */
@Entity
@Table(schema = "zarc", name = "zarc_field_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ZarcFieldProfileJpaEntity {

    @Id
    @Column(name = "field_id", nullable = false)
    private Long fieldId;

    @Column(name = "management_code", nullable = false)
    private short managementCode;

    @Column(name = "management_level")
    private Short managementLevel;

    /** Cod_Solo do grupo escolhido pelo técnico; nulo sem solo salvo. Código numérico, sem CHECK de enum. */
    @Column(name = "soil_code")
    private Short soilCode;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by", length = 128)
    private String updatedBy;
}
