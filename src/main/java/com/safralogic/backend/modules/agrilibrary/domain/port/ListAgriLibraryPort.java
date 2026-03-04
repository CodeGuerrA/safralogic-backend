package com.safralogic.backend.modules.agrilibrary.domain.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;

public interface ListAgriLibraryPort {
    Page<AgriculturalLibrary> search(Long userId, AgriculturalLibraryType type, String name, Pageable pageable);
}
