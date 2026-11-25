package com.safralogic.backend.modules.producer.infrastructure.repository.adapter;

import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.producer.application.exception.ProducerBusinessException;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerSavePort;
import com.safralogic.backend.modules.producer.domain.port.ProducerUpdatePort;
import com.safralogic.backend.modules.producer.infrastructure.repository.ProducerRepository;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerFarmCountEnricher;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapper;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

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

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_producers_user_client_request";

    private final ProducerRepository producerRepository;
    private final ProducerPersistenceMapper mapper;
    private final IfMatchPrecondition ifMatch;
    private final ProducerFarmCountEnricher farmCounts;

    /**
     * O banco barrou uma duplicata que o validador não viu: outra escrita simultânea, ou a unicidade
     * global antiga ainda sem a troca de docs/sql/2026-11-producer-unique-per-account.sql. É recusa do
     * pedido (409), não falha do servidor: com 500, o app repetiria o envio para sempre.
     */
    private static void rejectDuplicate(DataAccessException e, Producer producer) {
        String detail = String.valueOf(e.getMostSpecificCause().getMessage());
        if (detail.contains("document)")) {
            throw new ProducerBusinessException(ProducerErrorCode.DOCUMENT_ALREADY_EXISTS,
                    "Documento já cadastrado", String.valueOf(producer.getId()), e);
        }
        if (detail.contains("email)")) {
            throw new ProducerBusinessException(ProducerErrorCode.EMAIL_ALREADY_EXISTS,
                    "E-mail já cadastrado", String.valueOf(producer.getId()), e);
        }
    }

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
            ProducerJpaEntity saved = producerRepository.saveAndFlush(entity); // a constraint estoura aqui
            log.info("Produtor salvo no banco com sucesso: id={}", saved.getId());
            Producer result = mapper.toDomain(saved);
            // Produtor novo segue sem contagem na resposta (como antes); o que já existia volta com ela.
            return producer.getId() == null ? result : farmCounts.enrich(result);
        } catch (ObjectOptimisticLockingFailureException gone) {
            throw gone; // registro excluído por outra requisição: o tratador global responde 404
        } catch (DataAccessException e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint: userId={}", producer.getUserId());
                throw new DuplicateClientRequestException(e);
            }
            rejectDuplicate(e, producer);
            log.error("Erro ao salvar produtor no banco: id={}, erro={}", producer.getId(), e.getMessage(), e);
            throw new ProducerBusinessException(
                    ProducerErrorCode.PRODUCER_CREATION_FAILED,
                    "Erro ao salvar produtor",
                    String.valueOf(producer.getId()),
                    e);
        }
    }

    /**
     * Persiste atualizações de dados de um produtor existente. Confere o If-Match com a linha
     * travada, na mesma transação da gravação.
     */
    @Override
    public Producer update(Producer producer) {
        log.debug("Atualizando produtor no banco: id={}", producer.getId());
        try {
            // PUT com If-Match: trava a linha e confere a versão na mesma transação da gravação.
            ifMatch.verify(producerRepository.lockByIdAndUserId(producer.getId(), producer.getUserId()));
            ProducerJpaEntity entity = mapper.toJpaEntity(producer);
            // saveAndFlush: o @PreUpdate roda no flush; sem ele o ETag da resposta seria o da versão anterior.
            ProducerJpaEntity updated = producerRepository.saveAndFlush(entity);
            log.info("Produtor atualizado no banco com sucesso: id={}", updated.getId());
            return farmCounts.enrich(mapper.toDomain(updated));
        } catch (ObjectOptimisticLockingFailureException gone) {
            throw gone; // registro excluído por outra requisição: o tratador global responde 404
        } catch (DataAccessException e) {
            log.error("Erro ao atualizar produtor no banco: id={}, erro={}", producer.getId(), e.getMessage(), e);
            throw new ProducerBusinessException(
                    ProducerErrorCode.PRODUCER_UPDATE_FAILED,
                    "Erro ao atualizar produtor",
                    String.valueOf(producer.getId()),
                    e);
        }
    }

    /**
     * Persiste uma lista de produtores em batch (saveAll do JpaRepository).
     * Evita N queries individuais na cascata de soft delete de usuários.
     */
    @Override
    public List<Producer> saveAll(List<Producer> producers) {
        log.debug("Desativando {} produtores em batch", producers.size());
        try {
            List<ProducerJpaEntity> entities = producers.stream()
                    .map(mapper::toJpaEntity)
                    .toList();
            // Sem contagem de fazendas: o lote só serve à cascata de exclusão, nada sai na resposta.
            return producerRepository.saveAll(entities).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao desativar produtores em batch: erro={}", e.getMessage(), e);
            throw new ProducerBusinessException(ProducerErrorCode.PRODUCER_DEACTIVATION_FAILED,
                    "Erro ao desativar produtores em batch", null, e);
        }
    }
}
