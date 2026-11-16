package com.safralogic.backend.modules.ndvi.domain.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import com.safralogic.backend.modules.ndvi.domain.model.GeoPoint;
import com.safralogic.backend.modules.ndvi.domain.model.AreaReading;
import com.safralogic.backend.modules.ndvi.domain.model.ReadingArea;
import com.safralogic.backend.modules.ndvi.domain.model.SatelliteScene;
import com.safralogic.backend.modules.ndvi.domain.model.VegetationSource;

/**
 * Contrato do domínio para obter imagens de satélite sobre um ponto. A troca de fonte (Sentinel-2 pelo
 * Planetary Computer, MODIS pelo SATVeg da Embrapa, Copernicus) é a troca de um adapter, sem tocar na regra.
 *
 * <p>As consultas são assíncronas porque a leitura pode demorar mais que o pedido está disposto a esperar: o
 * futuro continua em voo (e cai no cache) mesmo depois que o pedido desiste dele. O resultado:
 * <ul>
 * <li>{@code Optional.empty()}: o provedor falhou ou recusou. Nunca quer dizer "sem imagem" nem "lavoura boa";</li>
 * <li>futuro que termina com exceção (ex.: fila cheia): a consulta nem foi feita, está pendente.</li>
 * </ul>
 */
public interface SatelliteScenePort {

    /** A função está ligada? Desligada, o serviço nem consulta o provedor. */
    boolean isEnabled();

    /** O provedor está em pausa (limitou com 429 ou ficou indisponível com 503)? Nada é consultado até passar. */
    boolean isPaused();

    VegetationSource source();

    /**
     * Cenas que cobrem o ponto, da mais antiga para a mais nova. A consulta é feita por meses inteiros: a lista
     * pode trazer dias fora de {@code from..to}, e quem chama filtra o período.
     */
    CompletableFuture<Optional<List<SatelliteScene>>> findScenes(GeoPoint point, LocalDate from, LocalDate to);

    /** A média dos pixels do quadrado numa cena, com as contagens de pixels limpos e com dado. */
    CompletableFuture<Optional<AreaReading>> readArea(ReadingArea area, SatelliteScene scene);
}
