package com.safralogic.backend.modules.producer.domain.dto.response;

/** O que quem está fora do módulo lê de um produtor: o id e o nome (a fazenda só monta o nome do produtor dela). */
public record ProducerRef(Long id, String name) {
}
