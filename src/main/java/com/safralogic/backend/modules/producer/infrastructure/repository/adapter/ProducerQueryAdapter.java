package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.producer.application.exception.ProducerPersistenceException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerListPort;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA: Responsável por consultar produtores no banco de dados.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 * - ProducerFindPort: busca por ID (apenas ativos, via @SQLRestriction na
 * entidade)
 * - ProducerListPort: listagem paginada (apenas ativos)
 *
 * SEGURANÇA: Todas as queries são gerenciadas pelo JPA/Hibernate via
 * PreparedStatements.
 * Nenhum valor é concatenado diretamente em SQL.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProducerQueryAdapter implements ProducerFindPort, ProducerListPort {

    private final ProducerRepository producerRepository;
    private final ProducerPersistenceMapper mapper;

    /**
     * Busca um produtor por ID.
     * Retorna Optional.empty() se não existir ou estiver inativo
     * (via @SQLRestriction).
     */
    @Override
    public Optional<Producer> findById(Long id) {
        log.debug("Buscando produtor por id={}", id);
        try {
            return producerRepository.findById(id).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao buscar produtor por id={}: {}", id, e.getMessage(), e);
            throw new ProducerPersistenceException(
                    ProducerErrorCode.PRODUCER_NOT_FOUND.getMessageKey(),
                    "Erro ao buscar produtor por ID",
                    id,
                    e);
        }
    }

    /**
     * Lista todos os produtores ativos com paginação.
     * A @SQLRestriction na ProducerJpaEntity filtra automaticamente inativos.
     */
    @Override
    public Page<Producer> findAll(Pageable pageable) {
        log.debug("Listando produtores: page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());
        try {
            return producerRepository.findAll(pageable).map(mapper::toDomain);
        } catch (DataAccessException e) {
            log.error("Erro ao listar produtores: {}", e.getMessage(), e);
            throw new ProducerPersistenceException(
                    ProducerErrorCode.PRODUCER_NOT_FOUND.getMessageKey(),
                    "Erro ao listar produtores",
                    null,
                    e);
        }
    }
}
