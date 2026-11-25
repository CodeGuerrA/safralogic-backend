package com.safralogic.backend.modules.sync.infrastructure.tombstone;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Lápide de exclusão definitiva: só os ids que sumiram de vez, com o dono resolvido na hora da exclusão
 * (a linha original deixa de existir). Guardada por 180 dias; cursor mais velho recebe 410 e refaz a carga.
 *
 * <p>A entidade é texto, não enum, para um tipo novo de sincronização não esbarrar em CHECK do banco.
 * A data é timestamp sem fuso, igual às demais tabelas do sistema (hora de Brasília), porque o feed
 * compara estas datas com as das outras tabelas na mesma ordenação. O índice de feed segue a consulta:
 * igualdade em (entidade, dono) e faixa em (data, id).
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(schema = "sync", name = "sync_tombstones", indexes = {
        @Index(name = "idx_sync_tombstones_feed", columnList = "entity, owner_id, deleted_at, entity_id"),
        @Index(name = "idx_sync_tombstones_deleted_at", columnList = "deleted_at")
})
public class SyncTombstoneJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entity", nullable = false, length = 40)
    private String entity;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "owner_id", nullable = false)
    private String ownerId;

    @Column(name = "deleted_at", nullable = false)
    private LocalDateTime deletedAt;
}
