package com.safralogic.backend.modules.user.infrastructure.repository.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.infrastructure.repository.entity.UserJpaEntity;

/**
 * PERSISTENCE MAPPER: Converte entre o Domínio (regras de negócio) e o Banco de
 * Dados (Tabelas). Protege seu domínio de mudanças no banco.
 */
@Mapper(componentModel = "spring")
public interface UserPersistenceMapper {

    /**
     * Converte uma entidade de domínio para entidade JPA.
     *
     * @param user entidade de domínio
     * @return entidade JPA
     */
    UserJpaEntity toJpaEntity(User user);

    /**
     * Converte uma entidade JPA para entidade de domínio.
     *
     * @param entity entidade JPA
     * @return entidade de domínio
     */
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    User toDomain(UserJpaEntity entity);
}
