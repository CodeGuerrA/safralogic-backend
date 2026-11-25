package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter;

import java.util.Collection;
import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.agrilibrary.application.exception.AgriLibraryBusinessException;
import com.safralogic.backend.modules.agrilibrary.domain.dto.response.AgriLibraryRef;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriLibraryErrorCode;
import com.safralogic.backend.modules.agrilibrary.domain.port.AgriLibraryByIdsReader;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.AgriculturalLibraryRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * ADAPTER DE LEITURA para quem está fora do módulo: nome e tipo dos itens da biblioteca de uma lista de ids,
 * em uma consulta. Fica numa classe própria (um papel, uma porta) para o papel novo não mexer no adaptador de
 * persistência do módulo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AgriLibraryLookupAdapter implements AgriLibraryByIdsReader {

    private final AgriculturalLibraryRepository repository;

    @Override
    public List<AgriLibraryRef> findAllByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        try {
            return repository.findAllById(ids).stream()
                    .map(item -> new AgriLibraryRef(item.getId(), item.getName(), item.getType().name()))
                    .toList();
        } catch (DataAccessException e) {
            log.error("Erro ao buscar itens da biblioteca por ids: erro={}", e.getMessage(), e);
            throw new AgriLibraryBusinessException(AgriLibraryErrorCode.AGRILIBRARY_READ_FAILED,
                    "Erro ao buscar itens da biblioteca por ids", null, e);
        }
    }
}
