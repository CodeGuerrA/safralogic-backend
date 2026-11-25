package com.safralogic.backend.modules.farm.infrastructure.repository.adapter;

import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.farm.application.exception.FarmBusinessException;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmSavePort;
import com.safralogic.backend.modules.farm.domain.port.FarmUpdatePort;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.farm.infrastructure.repository.FarmRepository;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmFieldCountEnricher;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapper;

import com.safralogic.backend.shared.sync.ClientRequestConstraints;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE ESCRITA: Responsável por persistir e atualizar fazendas no banco.
 * Isola o domínio de detalhes JPA — o domínio nunca conhece JPA diretamente.
 *
 * Implementa:
 * - FarmSavePort: salva uma fazenda (nova, atualizada ou após soft delete)
 * - FarmUpdatePort: persiste atualizações de uma fazenda existente
 *
 * SEGURANÇA: Toda escrita é feita via PreparedStatements do JPA/Hibernate.
 * Nenhum valor é concatenado diretamente em SQL.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional
public class FarmPersistenceAdapter implements FarmSavePort, FarmUpdatePort {

    private static final String CLIENT_REQUEST_CONSTRAINT = "uk_farms_user_client_request";

    private final FarmRepository farmRepository;
    private final FarmPersistenceMapper mapper;
    private final IfMatchPrecondition ifMatch;
    private final FarmFieldCountEnricher fieldCounts;

    /**
     * Salva ou atualiza uma fazenda no banco.
     * Usado tanto para criação quanto para soft delete (farm.deactivate() →
     * save()).
     */
    @Override
    public Farm save(Farm farm) {
        log.debug("Salvando fazenda no banco: producerId={}", farm.getProducerId());
        try {
            // Converte domínio para JPA (dispara o método default do mapper para vincular o
            // producerId)
            FarmJpaEntity entity = mapper.toJpaEntity(farm);
            FarmJpaEntity saved = farmRepository.saveAndFlush(entity); // a constraint estoura aqui
            log.info("Fazenda salva no banco com sucesso: id={}", saved.getId());
            Farm result = mapper.toDomain(saved);
            // Fazenda nova segue sem contagem na resposta (como antes); a que já existia volta com ela.
            return farm.getId() == null ? result : fieldCounts.enrich(result);
        } catch (ObjectOptimisticLockingFailureException gone) {
            throw gone; // registro excluído por outra requisição: o tratador global responde 404
        } catch (DataAccessException e) {
            if (ClientRequestConstraints.violates(e, CLIENT_REQUEST_CONSTRAINT)) {
                log.info("Envio repetido barrado pela constraint: userId={}", farm.getUserId());
                throw new DuplicateClientRequestException(e);
            }
            log.error("Erro ao salvar fazenda no banco: producerId={}, erro={}", farm.getProducerId(), e.getMessage(),
                    e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_CREATION_FAILED,
                    "Erro ao salvar fazenda",
                    farm.getId(),
                    e);
        }
    }

    /**
     * Persiste atualizações de dados de uma fazenda existente.
     */
    @Override
    public Farm update(Farm farm) {
        log.debug("Atualizando fazenda no banco: id={}", farm.getId());
        try {
            // Converte domínio para JPA (dispara o método default do mapper para vincular o
            // producerId)
            // PUT/PATCH com If-Match: trava a linha e confere a versão na mesma transação da gravação.
            ifMatch.verify(farmRepository.lockByIdAndUserId(farm.getId(), farm.getUserId()));
            FarmJpaEntity entity = mapper.toJpaEntity(farm);
            // saveAndFlush: o @PreUpdate roda no flush; sem ele o ETag da resposta seria o da versão anterior.
            FarmJpaEntity updated = farmRepository.saveAndFlush(entity);
            log.info("Fazenda atualizada no banco com sucesso: id={}", updated.getId());
            return fieldCounts.enrich(mapper.toDomain(updated));
        } catch (ObjectOptimisticLockingFailureException gone) {
            throw gone; // registro excluído por outra requisição: o tratador global responde 404
        } catch (DataAccessException e) {
            log.error("Erro ao atualizar fazenda no banco: id={}, erro={}", farm.getId(), e.getMessage(), e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_UPDATE_FAILED,
                    "Erro ao atualizar fazenda",
                    farm.getId(),
                    e);
        }
    }

    @Override
    public List<Farm> saveAll(List<Farm> farms) {
        log.debug("Salvando {} fazendas no banco", farms.size());
        try {
            List<FarmJpaEntity> entities = farms.stream()
                    .map(mapper::toJpaEntity)
                    .toList();
            // Sem contagem de talhões: o lote só serve à cascata de exclusão, nada sai na resposta.
            return farmRepository.saveAll(entities).stream()
                    .map(mapper::toDomain)
                    .toList();
        } catch (ObjectOptimisticLockingFailureException gone) {
            throw gone; // registro excluído por outra requisição: o tratador global responde 404
        } catch (DataAccessException e) {
            log.error("Erro ao salvar fazendas no banco: erro={}", e.getMessage(), e);
            throw new FarmBusinessException(
                    FarmErrorCode.FARM_DEACTIVATION_FAILED,
                    "Erro ao salvar fazendas",
                    null,
                    e);
        }
    }
}
