package com.safralogic.backend.modules.ndvi.domain.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.PixelReading;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;

/**
 * Contrato do domínio para obter imagens de satélite sobre um ponto. A troca de fonte (Sentinel-2 pelo
 * Planetary Computer, MODIS pelo SATVeg da Embrapa, Copernicus) é a troca de um adapter, sem tocar na regra.
 *
 * Vazio em qualquer método quer dizer "o provedor falhou ou limitou": nunca "sem imagem" nem "lavoura boa".
 */
public interface SatelliteScenePort {

    /** A função está ligada? Desligada, o serviço nem consulta o provedor. */
    boolean isEnabled();

    VegetationSource source();

    /** Cenas que cobrem o ponto no período (inclusive), da mais antiga para a mais nova. */
    Optional<List<SatelliteScene>> findScenes(GeoPoint point, LocalDate from, LocalDate to);

    /** O pixel do ponto numa cena. */
    Optional<PixelReading> readPixel(GeoPoint point, SatelliteScene scene);
}
