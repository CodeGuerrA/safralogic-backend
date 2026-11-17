package com.safralogic.backend.modules.zarc.domain.port;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.zarc.domain.model.PlantingWindow;
import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;
import com.safralogic.backend.modules.zarc.domain.model.ZarcMunicipality;

/** Leitura da tábua do ZARC já carregada no sistema. */
public interface ZarcWindowQueryPort {

    /** A tábua tem alguma linha carregada. Falso antes da primeira importação. */
    boolean hasData();

    /** O município da tábua com este nome (já normalizado, sem acento e em minúsculas) e esta UF. */
    Optional<ZarcMunicipality> findMunicipality(String normalizedName, String uf);

    /**
     * As janelas do município para as culturas, só da safra vigente de cada cultura: a mais recente carregada para
     * ela em qualquer município do país (todos os grupos de solo, ciclos, manejos e níveis de manejo; quem consulta escolhe). Município que não está na safra vigente
     * (saiu do zoneamento) não traz janela, nem a de safra antiga.
     */
    List<PlantingWindow> findLatestWindows(long ibgeCode, Collection<ZarcCrop> crops);
}
