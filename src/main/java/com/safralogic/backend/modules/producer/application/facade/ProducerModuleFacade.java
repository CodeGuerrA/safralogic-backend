package com.safralogic.backend.modules.producer.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * Interface da Facade principal para o módulo de Produtor.
 * Define o contrato de operações da camada de Aplicação disponíveis para a
 * camada de API.
 */
public interface ProducerModuleFacade {

    /**
     * Cria um novo produtor no sistema.
     *
     * @param request dados para criação
     * @return produtor criado
     */
    Producer createProducer(CreateProducerDomainRequest request);

    /**
     * Busca um produtor pelo ID.
     *
     * @param id ID do produtor
     * @return produtor encontrado
     */
    Producer findProducerById(Long id, String userId);

    /**
     * Lista todos os produtores ativos com paginação.
     *
     * @param userId   ID do usuário logado
     * @param pageable parâmetros de paginação
     * @return página de produtores
     */
    Page<Producer> listProducers(String userId, Pageable pageable);

    /**
     * Atualiza os dados de um produtor existente.
     *
     * @param request dados para atualização
     * @return produtor atualizado
     */
    Producer updateProducer(UpdateProducerDomainRequest request);

    /**
     * Realiza o soft delete de um produtor.
     *
     * @param id     ID do produtor a ser desativado
     * @param userId ID do usuário logado
     */
    void deleteProducer(Long id, String userId);

    /**
     * Busca produtores por nome (case-insensitive) ou documento.
     *
     * @param userId   ID do usuário logado
     * @param query    termo de busca
     * @param pageable parâmetros de paginação
     * @return página de produtores correspondentes
     */
    Page<Producer> searchProducers(String userId, String query, Pageable pageable);

    /**
     * Inativa logicamente todos os produtores associados ao userId.
     * Repassa o comando em cascata para os módulos inferiores.
     *
     * @param userId O usuário logado que está sendo inativado
     */
    void deactivateProducersByUserId(String userId);
}
