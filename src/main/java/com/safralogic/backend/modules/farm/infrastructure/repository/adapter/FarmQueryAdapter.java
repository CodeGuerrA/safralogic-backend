package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmListPort;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmDetailsMapper;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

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
    private final FarmDetailsMapper farmDetailsMapper;

    /** Fazenda ativa que este usuário criou com este identificador de envio (idempotência do app offline). */
    @Override
    public Optional<Farm> findByUserIdAndClientRequestId(String userId, UUID clientRequestId) {
        log.debug("Buscando fazenda por clientRequestId, userId={}", userId);
        try {
            return farmRepository.findByUserIdAndClientRequestId(userId, clientRequestId).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazenda por clientRequestId: {}", e.getMessage(), e);
            throw new FarmBusinessException(FarmErrorCode.FARM_READ_FAILED,
                    "Erro ao buscar fazenda por identificador de envio", null, e);
        }
    }

    @Override
    public Optional<Farm> findById(Long id, String userId) {
        log.debug("Buscando fazenda por id={}", id);
        try {
            return farmRepository.findByIdAndUserId(id, userId).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazenda por id={}: {}", id, e.getMessage(), e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_READ_FAILED,
                    "Erro ao buscar fazenda por ID",
                    id,
                    e);
        }
    }

    @Override
    public List<Farm> findByProducerId(Long producerId, String userId) {
        log.debug("Buscando a lista completa de fazendas do produtor: producerId={}", producerId);
        try {
            return farmRepository.findByProducerIdAndUserId(producerId, userId).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao listar de forma completa as fazendas do produtor: producerId={}, erro={}", producerId,
                    e.getMessage(), e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_READ_FAILED,
                    "Erro ao buscar as fazendas do produtor",
                    null,
                    e);
        }
    }

    @Override
    public List<Farm> findByName(String name, String userId) {
        log.debug("Buscando fazendas por nome: name={}, userId={}", name, userId);
        try {
            return farmRepository.findByNameAndUserId(name, userId).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazendas por nome: name={}, erro={}", name, e.getMessage(), e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_READ_FAILED,
                    "Erro ao buscar fazendas por nome",
                    null,
                    e);
        }
    }

    /**
     * Lista todas as fazendas ativas de um produtor com paginação.
     */
    @Override
    public PageResult<Farm> listAll(Long producerId, String userId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        // O pageable inteiro: na página sem limite, getPageNumber() lança UnsupportedOperationException.
        log.debug("Listando fazendas: producerId={}, userId={}, pageable={}", producerId, userId, pageable);
        try {
            // Se o producerId for enviado, filtra por Produtor + Usuário
            if (producerId != null) {
                return SpringPages.toResult(
                        farmRepository.findAllByProducerIdAndUserId(producerId, userId, pageable).map(mapper::toDomain));
            }
            // Se o producerId for nulo, busca todas as fazendas do usuario.
            return SpringPages.toResult(farmRepository.findAllByUserId(userId, pageable).map(mapper::toDomain));
        } catch (DataAccessException e) {
            log.error("Erro ao listar fazendas: producerId={}, userId={}, erro={}", producerId, userId, e.getMessage(),
                    e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_READ_FAILED,
                    "Erro ao listar fazendas",
                    null,
                    e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<FarmResponseDetails> findByUserId(String userId) {

        try {
            return farmRepository.findByUserId(userId).stream()
                    .map(farmDetailsMapper::toDetails)
                    .toList();

        } catch (DataAccessException e) {
            log.error("Erro ao buscar fazendas por userId: userId={}, erro={}", userId, e.getMessage(), e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_READ_FAILED,
                    "Erro ao buscar fazendas por userId",
                    null,
                    e);
        }
    }
}
