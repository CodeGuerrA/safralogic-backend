package com.safralogic.backend.modules.agrilibrary.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.agrilibrary.domain.dto.CreateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.dto.UpdateAgriLibraryDomainRequest;
import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

/**
 * Ponto de entrada obrigatório para o Controller.
 */
public interface AgriculturalLibraryFacade {
    AgriculturalLibrary create(CreateAgriLibraryDomainRequest request);

    AgriculturalLibrary findById(Long id, String userId);

    AgriculturalLibrary update(UpdateAgriLibraryDomainRequest request);

    void delete(Long id, String userId);

    Page<AgriculturalLibrary> search(String userId, AgriculturalLibraryType type, String name, Pageable pageable);

}
