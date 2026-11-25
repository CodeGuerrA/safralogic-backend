package com.safralogic.backend.modules.farm.infrastructure.repository;

/** Linha da contagem agrupada de fazendas ativas por produtor (resultado da consulta do {@link FarmRepository}). */
public record FarmCountByProducer(Long producerId, Long total) {
}
