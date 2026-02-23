package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE PERSISTÊNCIA: Implementa os ports de domínio usando JPA.
 * Isola o domínio de detalhes do banco de dados — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 *   - ProducerSavePort: salva um produtor (novo ou atualizado, inclusive soft delete)
 *   - ProducerFindPort: busca produtores por ID (apenas ativos, via @SQLRestriction)
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ProducerPersistenceAdapter implements ProducerSavePort, ProducerFindPort {

    private final ProducerRepository producerRepository;
    private final ProducerPersistenceMapper mapper;

    /**
     * Salva ou atualiza um produtor no banco.
     * Usado tanto para criação quanto para soft delete (producer.deactivate() → save()).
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
            throw new RuntimeException("Erro ao salvar produtor", e);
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
            throw new RuntimeException("Erro ao buscar produtor por ID", e);
        }
    }
}
