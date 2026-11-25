package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerListPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSearchPort;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerFarmCountEnricher;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerMapperDetails;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA: Responsável por consultar produtores no banco de dados.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 * - ProducerFindPort: busca por ID (apenas ativos)
 * - ProducerListPort: listagem paginada e listagem total por usuário
 * - ProducerSearchPort: busca por nome ou documento (barra de pesquisa)
 *
 * SEGURANÇA: Todas as queries são gerenciadas pelo JPA/Hibernate via
 * PreparedStatements.
 * Nenhum valor é concatenado diretamente em SQL.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProducerQueryAdapter implements ProducerFindPort, ProducerListPort, ProducerSearchPort {

    private final ProducerRepository producerRepository;
    private final ProducerPersistenceMapper mapper;
    private final ProducerMapperDetails producerMapper;
    private final ProducerFarmCountEnricher farmCounts;

    /** Produtor ativo que este usuário criou com este identificador de envio (idempotência do app offline). */
    @Override
    public Optional<Producer> findByUserIdAndClientRequestId(String userId, UUID clientRequestId) {
        log.debug("Buscando produtor por clientRequestId, userId={}", userId);
        try {
            return producerRepository.findByUserIdAndClientRequestId(userId, clientRequestId).map(mapper::toDomain)
                    .map(farmCounts::enrich);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar produtor por clientRequestId: erro={}", e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro ao buscar produtor por identificador de envio", null, e);
        }
    }

    @Override
    public Optional<Producer> findById(Long id, String userId) {
        log.debug("Buscando produtor por id={} e userId={}", id, userId);
        try {
            return producerRepository.findByIdAndUserId(id, userId).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar produtor por id={} e userId={}: {}", id, userId, e.getMessage(), e);
            throw new ProducerBusinessException(
                    ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao buscar produtor por ID",
                    String.valueOf(id),
                    e);
        }
    }

    @Override
    public Optional<Producer> findByIdWithFarmCount(Long id, String userId) {
        return findById(id, userId).map(farmCounts::enrich);
    }

    @Override
    public List<Producer> findByUserId(String userId) {
        log.debug("Buscando lista completa de produtores: userId={}", userId);
        try {
            return producerRepository.findByUserId(userId).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao listar todos os produtores para o userId={}: {}", userId, e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao buscar os produtores", userId, e);
        }
    }

    @Override
    public List<Producer> findByName(String userId, String name) {
        log.debug("Buscando produtores por nome: userId={}, name={}", userId, name);
        try {
            return farmCounts.enrichAll(producerRepository.findByName(userId, name).stream()
                    .map(mapper::toDomain)
                    .toList());
        } catch (DataAccessException e) {
            log.error("Erro ao buscar produtores por nome para o userId={}: {}", userId, e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao buscar os produtores por nome", userId, e);
        }
    }

    /**
     * Lista todos os produtores ativos com paginação.
     * A @SQLRestriction na ProducerJpaEntity filtra automaticamente inativos.
     */
    @Override
    public PageResult<Producer> findAll(String userId, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        log.debug("Listando produtores para o userId={}: page={}, size={}", userId, pageable.getPageNumber(),
                pageable.getPageSize());
        try {
            return toResult(producerRepository.findAllProducers(userId, pageable));
        } catch (DataAccessException e) {
            log.error("Erro ao listar produtores para o usuário {}: {}", userId, e.getMessage(), e);
            throw new ProducerBusinessException(
                    ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao listar produtores",
                    userId,
                    e);
        }
    }

    /**
     * Busca produtores pelo início do nome (case-insensitive). O documento não entra na busca:
     * é guardado como hash. Usada pela barra de pesquisa do frontend.
     */
    @Override
    public PageResult<Producer> search(String userId, String query, PageQuery pageQuery) {
        Pageable pageable = SpringPages.toPageable(pageQuery);
        log.debug("Buscando produtores para o userId={}: query='{}', page={}, size={}", userId, query,
                pageable.getPageNumber(), pageable.getPageSize());
        try {
            return toResult(producerRepository.search(userId, query, pageable));
        } catch (DataAccessException e) {
            log.error("Erro ao buscar produtores para o usuário {} com query='{}': {}", userId, query, e.getMessage(),
                    e);
            throw new ProducerBusinessException(
                    ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao buscar produtores por query",
                    userId,
                    e);
        }
    }

    @Override
    public List<ProducerResponseDetails> findAllDetailsByUserId(String userId) {
        log.debug("Buscando todos os detalhes de produtores para o userId={}", userId);
        try {
            List<ProducerJpaEntity> producers = producerRepository.findByUserId(userId);
            Map<Long, Integer> counts = farmCounts.countsByProducerId(producers.stream().map(ProducerJpaEntity::getId).toList());
            return producers.stream()
                    .map(producer -> producerMapper.toDetails(producer, counts.getOrDefault(producer.getId(), 0)))
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao buscar detalhes de produtores para o userId={}: {}", userId, e.getMessage(), e);
            throw new ProducerBusinessException(
                    ProducerErrorCode.PRODUCER_READ_FAILED,
                    "Erro técnico ao buscar detalhes de produtores",
                    userId,
                    e);
        }
    }

    /** Mapeia a página para o domínio e preenche a contagem de fazendas da página inteira de uma vez. */
    private PageResult<Producer> toResult(Page<ProducerJpaEntity> page) {
        Page<Producer> producers = page.map(mapper::toDomain);
        farmCounts.enrichAll(producers.getContent());
        return SpringPages.toResult(producers);
    }
}
