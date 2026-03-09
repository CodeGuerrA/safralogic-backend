package com.safralogic.backend.modules.producer.fixture;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.producer.api.dto.request.CreateProducerRequest;
import com.safralogic.backend.modules.producer.api.dto.request.UpdateProducerRequest;
import com.safralogic.backend.modules.producer.api.dto.response.ProducerResponse;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;

/**
 * FIXTURE FACTORY: Fábrica de dados para os testes do módulo Producer.
 * Centraliza a criação de objetos de teste para evitar duplicação de código,
 * facilitar a manutenção e garantir a padronização dos cenários de teste.
 */
public final class ProducerFixture {

    private ProducerFixture() {
    }

    /**
     * Retorna uma instância da entidade {@link Producer} válida e sem
     * identificador.
     * Ideal para testes de persistência onde o ID deve ser gerado pelo banco.
     */
    public static Producer validProducer() {
        return Producer.builder()
                .name("João da Silva")
                .email("joao.silva@email.com")
                .phone("(34) 3333-4444")
                .whatsapp("(34) 99999-8888")
                .document("123.456.789-00")
                .documentType(DocumentType.CPF)
                .active(true)
                .build();
    }

    /**
     * Retorna uma instância da entidade {@link Producer} completa com
     * identificador.
     * Utilizada principalmente em mocks de serviços e consultas de domínio.
     */
    public static Producer validProducerWithId() {
        return Producer.builder()
                .id(1L)
                .name("João da Silva")
                .email("joao.silva@email.com")
                .phone("(34) 3333-4444")
                .whatsapp("(34) 99999-8888")
                .document("123.456.789-00")
                .documentType(DocumentType.CPF)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();
    }

    /**
     * Retorna uma entidade JPA {@link ProducerJpaEntity} para testes de
     * infraestrutura.
     */
    public static ProducerJpaEntity validJpaEntity() {
        return ProducerJpaEntity.builder()
                .id(1L)
                .name("João da Silva")
                .email("joao.silva@email.com")
                .phone("(34) 3333-4444")
                .whatsapp("(34) 99999-8888")
                .document("123.456.789-00")
                .documentType(DocumentType.CPF)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();
    }

    /**
     * Retorna um DTO de requisição de domínio para criação de produtores.
     */
    public static CreateProducerDomainRequest validCreateDomainRequest() {
        return new CreateProducerDomainRequest(
                "João da Silva",
                "joao.silva@email.com",
                "(34) 3333-4444",
                "(34) 99999-8888",
                "123.456.789-00",
                DocumentType.CPF,
                "user-test");
    }

    /**
     * Retorna um DTO de requisição de domínio para atualização de produtores.
     */
    public static UpdateProducerDomainRequest validUpdateDomainRequest() {
        return new UpdateProducerDomainRequest(
                1L,
                "João da Silva Atualizado",
                "joao.atualizado@email.com",
                "(34) 3333-5555",
                "(34) 99999-7777",
                "123.456.789-00",
                DocumentType.CPF,
                "user-test");
    }

    /**
     * Retorna um DTO de requisição de API para criação de produtores (CPF).
     */
    public static CreateProducerRequest validCreateRequest() {
        return new CreateProducerRequest(
                "João da Silva",
                "joao.silva@email.com",
                "(34) 3333-4444",
                "(34) 99999-8888",
                "529.982.247-25",
                null);
    }

    /**
     * Retorna um DTO de requisição de API para atualização de produtores (CPF).
     */
    public static UpdateProducerRequest validUpdateRequest() {
        return new UpdateProducerRequest(
                "João da Silva Atualizado",
                "joao.atualizado@email.com",
                "(34) 3333-5555",
                "(34) 99999-7777",
                "529.982.247-25",
                null);
    }

    /**
     * Retorna um DTO de resposta padrão da API de produtores.
     */
    public static ProducerResponse validResponse() {
        return new ProducerResponse(
                1L,
                "João da Silva",
                "joao.silva@email.com",
                "(34) 3333-4444",
                "(34) 99999-8888",
                "123.456.789-00",
                DocumentType.CPF,
                LocalDateTime.now(),
                null);
    }
}
