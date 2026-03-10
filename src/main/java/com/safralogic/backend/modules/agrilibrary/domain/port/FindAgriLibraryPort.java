package com.safralogic.backend.modules.agrilibrary.domain.port;

import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;

public interface FindAgriLibraryPort {
    Optional<AgriculturalLibrary> findByIdAndUserId(Long id, String userId);

    List<AgriculturalLibrary> findByUserId(String userId);
}
