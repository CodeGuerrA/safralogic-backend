package com.safralogic.backend.modules.soilanalysis.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerListPort;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ListSoilAnalysisLayersService {

    private final SoilAnalysisLayerListPort listPort;

    public List<SoilAnalysisLayer> execute(Long soilAnalysisId) {
        return listPort.listBySoilAnalysisId(soilAnalysisId);
    }
}
