package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.operation.domain.dto.response.OperationAIPendingResponse;
import com.safralogic.backend.modules.operation.domain.entity.Operation;

/**
 * Port de consulta para operações.
 *
 * <p>
 * Define as operações de busca pontual e em lista que o domínio pode realizar
 * sem conhecer os detalhes de infraestrutura (JPA, SQL, etc.).
 */
public interface OperationFindPort {

    /**
     * Busca uma operação pelo seu ID.
     *
     * @param id identificador único da operação
     * @return {@code Optional} com a operação, ou vazio se não existir/inativa
     */
    Optional<Operation> findById(Long id);

    /**
     * Busca uma operação pelo ID, restrita ao usuário dono.
     *
     * <p>
     * É esta a busca que todo acesso pontual vindo de requisição deve usar. O
     * {@link #findById(Long)} não filtra por dono e só cabe em fluxo interno onde
     * a posse já foi verificada antes.
     *
     * @param id     identificador único da operação
     * @param userId usuário dono da fazenda à qual a operação pertence
     * @return {@code Optional} com a operação, ou vazio se não existir OU for de
     *         outro usuário — os dois casos são deliberadamente indistinguíveis
     */
    Optional<Operation> findByIdAndUserId(Long id, String userId);

    /**
     * Como {@link #findByIdAndUserId}, mas trava a linha até o fim da transação de quem chama
     * (SELECT ... FOR UPDATE). Para ler-alterar-gravar: editar, finalizar, reabrir e reagendar não podem
     * gravar a operação inteira a partir de uma leitura que outra requisição já desatualizou. Exige
     * transação aberta no chamador.
     */
    Optional<Operation> findByIdAndUserIdForUpdate(Long id, String userId);

    /**
     * Retorna todas as operações ativas de um talhão (sem paginação).
     * Utilizado exclusivamente na cascata de soft delete.
     *
     * @param fieldId ID do talhão dono das operações
     * @return lista de operações ativas vinculadas ao talhão
     */
    List<Operation> findByFieldId(Long fieldId);

    /** Operação ativa que este usuário criou com este identificador de envio; nunca a de outro usuário. */
    Optional<Operation> findByCreatorAndClientRequestId(String createdBy, UUID clientRequestId);

    boolean existsPendingByCycleId(Long cycleId);

    /**
     * Busca operações com status PENDING por nome de talhão e ID de usuário.
     *
     * @param fieldName Nome (parcial) do talhão
     * @param userId    ID do usuário
     * @return Lista de operações encontradas
     */
    List<OperationAIPendingResponse> findPendingByFieldNameAndUserId(String fieldName, String userId);
}
