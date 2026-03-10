package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.producer.application.exception.ProducerPersistenceException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.producer.domain.port.ProducerUpdatePort;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE ESCRITA: Responsável por persistir e atualizar produtores no
 * banco.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 * - ProducerSavePort: salva um produtor (novo, atualizado ou após soft delete);
 * saveAll para batch
 * - ProducerUpdatePort: persiste atualizações de um produtor existente
 *
 * SEGURANÇA: Toda escrita é feita via PreparedStatements do JPA/Hibernate.
 * Nenhum valor é concatenado diretamente em SQL.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional
public class ProducerPersistenceAdapter implements ProducerSavePort, ProducerUpdatePort {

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
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            log.warn("Falha de integridade ao salvar produtor no banco: id={}, erro={}", producer.getId(),
                    e.getMessage());
            throw e; // Deixa o AdvancedGlobalExceptionHandler cuidar do 409 Conflict
        } catch (DataAccessException e) {
            log.error("Erro ao salvar produtor no banco: id={}, erro={}", producer.getId(), e.getMessage(), e);
            throw new ProducerPersistenceException(
                    "Erro ao salvar produtor",
                    producer.getId(),
                    e);
        }
    }

    /**
     * Persiste atualizações de dados de um produtor existente.
     */
    @Override
    public Producer update(Producer producer) {
        log.debug("Atualizando produtor no banco: id={}", producer.getId());
        try {
            ProducerJpaEntity entity = mapper.toJpaEntity(producer);
            ProducerJpaEntity updated = producerRepository.save(entity);
            log.info("Produtor atualizado no banco com sucesso: id={}", updated.getId());
            return mapper.toDomain(updated);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            log.warn("Falha de integridade ao atualizar produtor no banco: id={}, erro={}", producer.getId(),
                    e.getMessage());
            throw e; // Deixa o AdvancedGlobalExceptionHandler cuidar do 409 Conflict
        } catch (DataAccessException e) {
            log.error("Erro ao atualizar produtor no banco: id={}, erro={}", producer.getId(), e.getMessage(), e);
            throw new ProducerPersistenceException(
                    "Erro ao atualizar produtor",
                    producer.getId(),
                    e);
        }
    }

    /**
     * Persiste uma lista de produtores em batch (saveAll do JpaRepository).
     * Evita N queries individuais na cascata de soft delete de usuários.
     */
    @Override
    public List<Producer> saveAll(List<Producer> producers) {
        log.debug("Salvando {} produtores em batch", producers.size());
        try {
            List<ProducerJpaEntity> entities = producers.stream()
                    .map(mapper::toJpaEntity)
                    .collect(Collectors.toList());
            return producerRepository.saveAll(entities).stream()
                    .map(mapper::toDomain)
                    .collect(Collectors.toList());
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            log.warn("Falha de integridade ao salvar produtores em batch: erro={}", e.getMessage());
            throw e; // Deixa o AdvancedGlobalExceptionHandler cuidar do 409 Conflict
        } catch (DataAccessException e) {
            log.error("Erro ao salvar produtores em batch: erro={}", e.getMessage(), e);
            throw new ProducerPersistenceException("Erro ao salvar produtores em batch", null, e);
        }
    }
}
