package com.safralogic.backend.modules.user.infrastructure.repository.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Um pedido de limpeza remota por usuário: o id é o do Keycloak, e pedir de novo só renova a data. */
@Entity
@Table(schema = "account", name = "user_remote_wipe_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RemoteWipeRequestJpaEntity {

    @Id
    @Column(name = "user_keycloak_id", nullable = false, updatable = false)
    private String keycloakId;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;
}
