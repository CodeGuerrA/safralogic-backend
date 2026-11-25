package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Tabela 'zarc_source_versions': a versão da fonte (data de modificação do recurso no catálogo do MAPA) com que cada
 * safra foi gravada. A carga semanal a compara com o catálogo e pula a safra que não mudou. Gravada por JDBC junto
 * com a troca da safra; a entidade existe para o Hibernate criar a tabela, como no resto do sistema.
 */
@Entity
@Table(schema = "zarc", name = "zarc_source_versions")
@Getter
@NoArgsConstructor
public class ZarcSourceVersionJpaEntity {

    @Id
    @Column(name = "safra", nullable = false, length = 9)
    private String safra;

    @Column(name = "source_version", nullable = false, length = 64)
    private String sourceVersion;

    @Column(name = "loaded_at", nullable = false)
    private Instant loadedAt;
}
