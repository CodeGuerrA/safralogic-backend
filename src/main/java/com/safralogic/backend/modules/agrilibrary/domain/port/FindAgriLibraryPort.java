package com.safralogic.backend.modules.agrilibrary.domain.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;

/**
 * Port de consulta para a Biblioteca Agrícola.
 *
 * <p>
 * Define as operações de busca que o domínio pode realizar
 * sem conhecer os detalhes de infraestrutura (JPA, SQL, etc.).
 */
public interface FindAgriLibraryPort {

    /**
     * Busca um item da biblioteca pelo ID e pelo userId (isolamento de dados).
     *
     * @param id     identificador único do item
     * @param userId identificador do usuário proprietário
     * @return {@code Optional} com o item, ou vazio se não existir/inativo ou de
     *         outro usuário
     */
    Optional<AgriculturalLibrary> findByIdAndUserId(Long id, String userId);

    /**
     * Retorna todos os itens da biblioteca de um usuário (sem paginação).
     * Utilizado exclusivamente na cascata de soft delete.
     *
     * @param userId ID do usuário dono dos itens
     * @return lista de itens ativos vinculados ao usuário
     */
    List<AgriculturalLibrary> findByUserId(String userId);

    /** Reenvio do app: o item que ESTE usuário criou com este clientRequestId (nunca só pelo UUID). */
    Optional<AgriculturalLibrary> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);

    /**
     * Recupera o ID de um item da biblioteca agrícola buscando pelo seu nome exato.
     * Garante o isolamento de dados validando o userId.
     *
     * @param name   O nome do item a ser buscado.
     * @param userId O ID do usuário dono do dado.
     * @return Um Optional contendo o ID se encontrado.
     */
    Optional<Long> findIdByNameAndUserId(String name, String userId);

    /**
     * Existe item ATIVO deste usuário com este nome (sem diferenciar maiúsculas)?
     *
     * @param excludeId item a ignorar (o próprio, na atualização); nulo na criação
     */
    boolean existsActiveByName(String userId, String name, Long excludeId);

    /**
     * Recupera um item completo da biblioteca agrícola pelo nome exato e userId.
     *
     * @param name   O nome do item a ser buscado.
     * @param userId O ID do usuário dono do dado.
     * @return Um Optional contendo o item se encontrado.
     */
    Optional<AgriculturalLibrary> findByNameAndUserId(String name, String userId);
}
