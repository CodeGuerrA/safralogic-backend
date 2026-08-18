package com.safralogic.backend.modules.farm.fixture;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.farm.api.dto.request.CreateFarmRequest;
import com.safralogic.backend.modules.farm.api.dto.request.UpdateFarmRequest;
import com.safralogic.backend.modules.farm.api.dto.response.FarmResponse;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * FIXTURE FACTORY: Fábrica de dados para os testes do módulo Farm.
 * Centraliza a criação de objetos de teste para evitar duplicação,
 * facilitar a manutenção e garantir a padronização dos cenários de teste.
 */
public final class FarmFixture {

    private FarmFixture() {
    }

    /**
     * Retorna uma instância da entidade {@link Farm} válida sem identificador.
     * Ideal para testes de persistência onde o ID é gerado pelo banco.
     */
    public static Farm validFarm() {
        return Farm.builder()
                .name("Fazenda Boa Vista")
                .city("Uberlândia")
                .state("MG")
                .producerId(1L)
                .active(true)
                .build();
    }

    /**
     * Retorna uma instância da entidade {@link Farm} completa com identificador.
     * Utilizada principalmente em mocks de serviços e consultas de domínio.
     */
    public static Farm validFarmWithId() {
        return Farm.builder()
                .id(1L)
                .name("Fazenda Boa Vista")
                .city("Uberlândia")
                .state("MG")
                .producerId(1L)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();
    }


    /**
     * Retorna uma fazenda com coordenada geográfica preenchida.
     * Coordenada real de área agrícola em Mato Grosso.
     */
    public static Farm farmWithLocation() {
        Farm farm = validFarmWithId();
        farm.updateLocation(-13.452134, -56.089201);
        return farm;
    }

    /**
     * Retorna uma entidade JPA {@link FarmJpaEntity} para testes de infraestrutura.
     */
    public static FarmJpaEntity validJpaEntity() {
        return FarmJpaEntity.builder()
                .id(1L)
                .name("Fazenda Boa Vista")
                .city("Uberlândia")
                .state("MG")
                .producer(ProducerJpaEntity.builder().id(1L).build())
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();
    }

    /**
     * Retorna um DTO de requisição de domínio para criação de fazendas.
     */
    public static CreateFarmDomainRequest validCreateDomainRequest() {
        return new CreateFarmDomainRequest(
                "Fazenda Boa Vista",
                "Uberlândia",
                "MG",
                1L,
                "user-test");
    }

    /**
     * Retorna um DTO de requisição de domínio para atualização de fazendas.
     */
    public static UpdateFarmDomainRequest validUpdateDomainRequest() {
        return new UpdateFarmDomainRequest(
                1L,
                "Fazenda Boa Vista Renovada",
                "Araguari",
                "GO",
                "user-test");
    }

    /**
     * Retorna um DTO de requisição de API para criação de fazendas.
     */
    public static CreateFarmRequest validCreateRequest() {
        return new CreateFarmRequest(
                "Fazenda Boa Vista",
                "Uberlândia",
                "MG",
                1L);
    }

    /**
     * Retorna um DTO de requisição de API para atualização de fazendas.
     */
    public static UpdateFarmRequest validUpdateRequest() {
        return new UpdateFarmRequest(
                "Fazenda Boa Vista Renovada",
                "Araguari",
                "GO");
    }

    /**
     * Retorna um DTO de resposta padrão da API de fazendas.
     */
    public static FarmResponse validResponse() {
        return new FarmResponse(
                1L,
                "Fazenda Boa Vista",
                "Uberlândia",
                "MG",
                1L,
                0,
                -13.452134,
                -56.089201,
                LocalDateTime.now(),
                null);
    }
}
