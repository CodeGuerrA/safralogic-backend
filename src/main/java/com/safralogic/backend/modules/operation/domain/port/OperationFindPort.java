package com.safralogic.backend.modules.operation.domain.port;

import java.util.List;
import java.util.Optional;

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
     * Retorna todas as operações ativas de um talhão (sem paginação).
     * Utilizado exclusivamente na cascata de soft delete.
     *
     * @param fieldId ID do talhão dono das operações
     * @return lista de operações ativas vinculadas ao talhão
     */
    List<Operation> findByFieldId(Long fieldId);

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
