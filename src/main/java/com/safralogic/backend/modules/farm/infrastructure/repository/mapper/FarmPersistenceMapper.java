package com.safralogic.backend.modules.farm.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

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
    @Mapping(target = "producer", source = "producerId")
    @Mapping(target = "fields", ignore = true)
    FarmJpaEntity toJpaEntity(Farm farm);

    /**
     * Converte uma entidade JPA para entidade de domínio.
     *
     * @param entity entidade JPA
     * @return entidade de domínio
     */
    @Mapping(target = "producerId", source = "entity.producer.id")
    Farm toDomain(FarmJpaEntity entity);

    /**
     * Método auxiliar para converter o ID do produtor em uma entidade JPA.
     * Permite que o MapStruct instancie a entidade corretamente.
     */
    default ProducerJpaEntity mapProducerIdToEntity(Long producerId) {
        if (producerId == null) {
            return null;
        }
        return ProducerJpaEntity.builder()
                .id(producerId)
                .build();
    }
}
