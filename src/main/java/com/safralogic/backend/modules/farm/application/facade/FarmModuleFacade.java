package com.safralogic.backend.modules.farm.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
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

    /** Como {@link #findFarmById}, com a quantidade de talhões: para a resposta HTTP que a devolve. */
    Farm findFarmWithFieldCount(Long id, String userId);

    /**
     * Lista todas as fazendas ativas de um produtor com paginação.
     *
     * @param producerId ID do produtor
     * @param pageable   parâmetros de paginação
     * @return página de fazendas
     */
    Page<Farm> listFarms(Long producerId, String userId, Pageable pageable);

    /**
     * Atualiza os dados de uma fazenda existente.
     *
     * @param request dados para atualização
     * @return fazenda atualizada
     */
    Farm updateFarm(UpdateFarmDomainRequest request);

    /**
     * Grava a coordenada geográfica de uma fazenda.
     *
     * @param request dados da localização
     * @return fazenda atualizada
     */
    Farm updateFarmLocation(UpdateFarmLocationDomainRequest request);

    /**
     * Realiza o soft delete de uma fazenda.
     *
     * @param id ID da fazenda a ser desativada
     */
    void deleteFarm(Long id, String userId);
}
