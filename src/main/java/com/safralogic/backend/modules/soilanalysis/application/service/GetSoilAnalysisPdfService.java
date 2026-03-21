package com.safralogic.backend.modules.soilanalysis.application.service;

import java.io.InputStream;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class GetSoilAnalysisPdfService {

    private final StorageReadPort storageReadPort;

    public InputStream execute(String objectKey) {
        log.debug("Buscando PDF de análise de solo: objectKey={}", objectKey);
        return storageReadPort.getObject(objectKey);
    }
}
