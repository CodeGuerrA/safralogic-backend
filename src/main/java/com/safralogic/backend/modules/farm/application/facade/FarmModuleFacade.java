package com.safralogic.backend.modules.farm.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.farm.domain.dto.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;

/**
 * Interface da Facade principal para o módulo de Fazenda.
 * Define o contrato de operações da camada de Aplicação disponíveis para a
 * camada de API.
 */
public interface FarmModuleFacade {

    /**
     * Cria uma nova fazenda associada a um produtor.
     *
     * @param request dados para criação
     * @return fazenda criada
     */
    Farm createFarm(CreateFarmDomainRequest request);

    /**
     * Busca uma fazenda pelo ID.
     *
     * @param id ID da fazenda
     * @return fazenda encontrada
     */
    Farm findFarmById(Long id, String userId);

    /**
     * Lista todas as fazendas ativas de um produtor com paginação.
     *
     * @param producerId ID do produtor
     * @param pageable   parâmetros de paginação
     * @return página de fazendas
     */
    Page<Farm> listFarmsByProducer(Long producerId, String userId, Pageable pageable);

    /**
     * Atualiza os dados de uma fazenda existente.
     *
     * @param request dados para atualização
     * @return fazenda atualizada
     */
    Farm updateFarm(UpdateFarmDomainRequest request);

    /**
     * Realiza o soft delete de uma fazenda.
     *
     * @param id ID da fazenda a ser desativada
     */
    void deleteFarm(Long id, String userId);

    /**
     * Inativa logicamente todas as fazendas associadas ao producerId.
     * Repassa o comando em cascata para os módulos inferiores.
     *
     * @param producerId O ID do produtor que está sendo inativado
     * @param userId     O usuário logado que deflagrou a ação
     */
    void deactivateFarmsByProducerId(Long producerId, String userId);
}
