package com.safralogic.backend.modules.agrilibrary.domain.port;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;

public interface SaveAgriLibraryPort {
    AgriculturalLibrary save(AgriculturalLibrary entity);
}
