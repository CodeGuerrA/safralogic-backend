package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.exception.FarmPersistenceException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmListPort;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA: Responsável por consultar fazendas no banco de dados.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 * - FarmFindPort: busca por ID (apenas ativas, via @SQLRestriction na entidade)
 * - FarmListPort: listagem paginada por producerId (apenas ativas)
 *
 * SEGURANÇA: Todas as queries são Derived Queries do Spring Data
 * (PreparedStatements
 * gerados automaticamente). Nenhum valor é concatenado diretamente em SQL.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FarmQueryAdapter implements FarmFindPort, FarmListPort {

    private final FarmRepository farmRepository;
    private final FarmPersistenceMapper mapper;

    /**
     * Busca uma fazenda por ID.
     * Retorna Optional.empty() se não existir ou estiver inativa
     * (via @SQLRestriction).
     */
    @Override
    public Optional<Farm> findById(Long id) {
        log.debug("Buscando fazenda por id={}", id);
        try {
            return farmRepository.findById(id).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazenda por id={}: {}", id, e.getMessage(), e);
            throw new FarmPersistenceException(
                    FarmErrorCode.FARM_NOT_FOUND.getMessageKey(),
                    "Erro ao buscar fazenda por ID",
                    id,
                    e);
        }
    }

    /**
     * Lista todas as fazendas ativas de um produtor com paginação.
     * A @SQLRestriction na FarmJpaEntity filtra automaticamente inativos.
     */
    @Override
    public Page<Farm> findAllByProducerId(Long producerId, Pageable pageable) {
        log.debug("Listando fazendas do produtor: producerId={}, page={}, size={}",
                producerId, pageable.getPageNumber(), pageable.getPageSize());
        try {
            return farmRepository.findAllByProducerId(producerId, pageable).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao listar fazendas do produtor: producerId={}, erro={}", producerId, e.getMessage(), e);
            throw new FarmPersistenceException(
                    FarmErrorCode.FARM_NOT_FOUND.getMessageKey(),
                    "Erro ao listar fazendas",
                    null,
                    e);
        }
    }
}
