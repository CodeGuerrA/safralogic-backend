package com.safralogic.backend.modules.user.api.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.user.api.dto.response.UserResponse;
import com.safralogic.backend.modules.user.domain.entity.User;

// API MAPPER: Converte entre o Domínio (regras de negócio) e o Mundo Externo (JSON/DTOs). Protege seu domínio de mudanças na API.
@Mapper(componentModel = "spring")
public interface UserMapper {

    // converte entidade User para DTO de resposta
    @Mapping(target = "id", source = "keycloakId")
    UserResponse toResponse(User user);

    // converte lista de entidades para lista de DTOs de resposta
    List<UserResponse> toResponseList(List<User> users);

}
