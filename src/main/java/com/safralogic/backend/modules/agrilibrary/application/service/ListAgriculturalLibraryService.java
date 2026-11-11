package com.safralogic.backend.modules.agrilibrary.application.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.domain.port.ListAgriLibraryPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ListAgriculturalLibraryService {

    private final ListAgriLibraryPort listPort;

    public Page<AgriculturalLibrary> execute(String userId, AgriculturalLibraryType type, String name,
            Pageable pageable) {
        log.debug("Listing agricultural library items: userId={}, type={}, name={}, pageable={}", userId, type, name,
                pageable);

        return SpringPages.toPage(
                listPort.search(userId, type, name, SpringPages.toQuery(pageable)), pageable);
    }
}
