package com.safralogic.backend.modules.field.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.field.domain.dto.response.FieldContext;

/**
 * Papel de quem lê talhões com fazenda, produtor e dono, em lote: o dono de um talhão é o da fazenda, que
 * mora em outro módulo, então quem precisa dele pede aqui no lugar de juntar as tabelas.
 */
public interface FieldContextReader {

    /** Os talhões ativos dos ids dados (com fazenda ativa); id inativo ou inexistente não volta. */
    List<FieldContext> findContextsByIds(Collection<Long> fieldIds);

    /** Todos os talhões ativos do usuário. */
    List<FieldContext> findContextsByOwner(String userId);

    /** Os talhões ativos do usuário cuja identificação contém o texto (parcial, sem diferenciar maiúsculas). */
    List<FieldContext> findContextsByOwnerAndIdentification(String userId, String identification);
}
