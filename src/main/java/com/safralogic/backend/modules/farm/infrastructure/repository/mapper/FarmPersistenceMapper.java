package com.safralogic.backend.modules.farm.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;

/**
 * PERSISTENCE MAPPER: Converte entre o Domínio (regras de negócio) e o Banco de
 * Dados (Tabelas).
 * Gerado automaticamente pelo MapStruct em tempo de compilação.
 */
@Mapper(componentModel = "spring")
public interface FarmPersistenceMapper {

    /**
     * Converte uma entidade de domínio para entidade JPA.
     *
     * @param farm entidade de domínio
     * @return entidade JPA
     */
    FarmJpaEntity toJpaEntity(Farm farm);

    /**
     * Converte uma entidade JPA para entidade de domínio.
     *
     * @param entity entidade JPA
     * @return entidade de domínio
     */
    @Mapping(target = "fieldCount", ignore = true) // vem do módulo de talhões, pelo FarmFieldCountEnricher
    Farm toDomain(FarmJpaEntity entity);
}
