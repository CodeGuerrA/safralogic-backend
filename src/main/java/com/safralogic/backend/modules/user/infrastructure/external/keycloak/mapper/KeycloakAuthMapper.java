package com.safralogic.backend.modules.user.infrastructure.external.keycloak.mapper;

import org.keycloak.representations.AccessTokenResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;

/**
 * Mapper MapStruct que converte AccessTokenResponse (tipo Keycloak) para
 * AuthTokenResult (tipo domínio).
 *
 * O campo "token" do Keycloak é mapeado para "accessToken" do domínio
 * via @Mapping.
 * Os campos "refreshToken" e "expiresIn" são mapeados automaticamente (mesmo
 * nome).
 * A implementação é gerada em tempo de compilação pelo MapStruct.
 */
@Mapper(componentModel = "spring")
public interface KeycloakAuthMapper {

    @Mapping(source = "token", target = "accessToken")
    AuthTokenResult toAuthTokenResult(AccessTokenResponse response);
}
