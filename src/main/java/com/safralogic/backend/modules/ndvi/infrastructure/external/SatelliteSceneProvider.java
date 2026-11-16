package com.safralogic.backend.modules.ndvi.infrastructure.external;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;

/**
 * O provedor de verdade, síncrono (bloqueia na rede). Quem o chama é só o cache assíncrono, de dentro do
 * pool de leituras: nenhum pedido HTTP do usuário bloqueia nele.
 */
public interface SatelliteSceneProvider {

    boolean isEnabled();

    boolean isPaused();

    VegetationSource source();

    Optional<List<SatelliteScene>> findScenes(GeoPoint point, LocalDate from, LocalDate to);

    Optional<AreaReading> readArea(ReadingArea area, SatelliteScene scene);
}
