package com.safralogic.backend.modules.agrilibrary.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.agrilibrary.domain.dto.response.AgriLibraryRef;

/**
 * Papel de quem só precisa do nome e do tipo dos itens ativos de uma lista de ids (a visita monta o nome de
 * cada item diagnóstico). Não confere dono: quem pergunta já tem o item guardado, e item excluído simplesmente
 * não volta. Devolve o contrato do papel ({@link AgriLibraryRef}), não a entidade do módulo dono.
 */
public interface AgriLibraryByIdsReader {

    List<AgriLibraryRef> findAllByIds(Collection<Long> ids);
}
