package com.safralogic.backend.modules.agrilibrary.domain.port;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface ListAgriLibraryPort {
    PageResult<AgriculturalLibrary> search(String userId, AgriculturalLibraryType type, String name, PageQuery pageQuery);
}
