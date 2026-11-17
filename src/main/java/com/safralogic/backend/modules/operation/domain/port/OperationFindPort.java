package com.safralogic.backend.modules.operation.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.operation.domain.entity.Operation;

/**
 * Port de consulta para operações.
 *
 * <p>
 * Define as operações de busca pontual e em lista que o domínio pode realizar
 * sem conhecer os detalhes de infraestrutura (JPA, SQL, etc.). As leituras por talhão, por envio idempotente,
 * do dono (com ou sem trava), de pendentes da safra e de pendentes por nome de talhão vêm dos papéis
 * {@link OperationsByFieldReader}, {@link OperationByClientRequestReader}, {@link OperationForUpdateReader},
 * {@link CyclePendingOperationsChecker} e {@link PendingOperationsByFieldNameReader}. O {@link #findById(Long)}
 * não filtra por dono e só cabe em fluxo interno onde a posse já foi verificada antes.
 */
public interface OperationFindPort extends OperationsByFieldReader, OperationByClientRequestReader,
        OperationForUpdateReader, CyclePendingOperationsChecker, PendingOperationsByFieldNameReader {

    /**
     * Busca uma operação pelo seu ID.
     *
     * @param id identificador único da operação
     * @return {@code Optional} com a operação, ou vazio se não existir/inativa
     */
    Optional<Operation> findById(Long id);
}
