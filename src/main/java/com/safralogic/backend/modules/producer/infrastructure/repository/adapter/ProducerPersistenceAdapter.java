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
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.producer.domain.port.ProducerUpdatePort;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE PERSISTÊNCIA: Implementa os ports de domínio usando JPA.
 * Isola o domínio de detalhes do banco de dados — o domínio nunca conhece JPA
 * diretamente.
 *
 * Implementa:
 * - ProducerSavePort: salva um produtor (novo ou atualizado, inclusive soft
 * delete)
 * - ProducerFindPort: busca produtores por ID (apenas ativos,
 * via @SQLRestriction)
 * - ProducerUpdatePort: atualiza dados de um produtor existente
 * - ProducerListPort: lista produtores com paginação (apenas ativos)
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional
public class ProducerPersistenceAdapter
        implements ProducerSavePort, ProducerFindPort, ProducerUpdatePort, ProducerListPort {

    private final ProducerRepository producerRepository;
    private final ProducerPersistenceMapper mapper;

    /**
     * Salva ou atualiza um produtor no banco.
     * Usado tanto para criação quanto para soft delete (producer.deactivate() →
     * save()).
     */
    @Override
    public Producer save(Producer producer) {
        log.debug("Salvando produtor no banco: id={}", producer.getId());
        try {
            ProducerJpaEntity entity = mapper.toJpaEntity(producer);
            ProducerJpaEntity saved = producerRepository.save(entity);
            log.info("Produtor salvo no banco com sucesso: id={}", saved.getId());
            return mapper.toDomain(saved);
        } catch (DataAccessException e) {
            log.error("Erro ao salvar produtor no banco: id={}, erro={}", producer.getId(), e.getMessage(), e);
            throw new ProducerPersistenceException(
                    ProducerErrorCode.PRODUCER_CREATION_FAILED.getMessageKey(),
                    "Erro ao salvar produtor",
                    producer.getId(),
                    e);
        }
    }

    /**
     * Busca um produtor por ID.
     * Retorna Optional.empty() se não existir ou estiver inativo (soft delete).
     */
    @Override
    @Transactional(readOnly = true)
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
     * Atualiza dados de um produtor existente no banco.
     */
    @Override
    public Producer update(Producer producer) {
        log.debug("Atualizando produtor no banco: id={}", producer.getId());
        try {
            ProducerJpaEntity entity = mapper.toJpaEntity(producer);
            ProducerJpaEntity updated = producerRepository.save(entity);
            log.info("Produtor atualizado no banco com sucesso: id={}", updated.getId());
            return mapper.toDomain(updated);
        } catch (DataAccessException e) {
            log.error("Erro ao atualizar produtor no banco: id={}, erro={}", producer.getId(), e.getMessage(), e);
            throw new ProducerPersistenceException(
                    ProducerErrorCode.PRODUCER_UPDATE_FAILED.getMessageKey(),
                    "Erro ao atualizar produtor",
                    producer.getId(),
                    e);
        }
    }

    /**
     * Lista todos os produtores ativos com paginação.
     * A @SQLRestriction na entidade JPA garante que apenas ativos são retornados.
     */
    @Override
    @Transactional(readOnly = true)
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
