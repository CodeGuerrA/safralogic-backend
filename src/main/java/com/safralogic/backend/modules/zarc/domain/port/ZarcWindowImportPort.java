package com.safralogic.backend.modules.zarc.domain.port;

import java.util.Collection;
import java.util.Iterator;
import java.util.Optional;

import com.safralogic.backend.modules.zarc.domain.model.MunicipalityWindow;

/** Gravação da tábua do ZARC no sistema. */
public interface ZarcWindowImportPort {

    /** A tábua tem alguma linha carregada. Falso antes da primeira importação. */
    boolean hasData();

    /**
     * A impressão digital (SHA-256) do arquivo com que a safra foi gravada pela última vez. Vazio se a safra nunca
     * entrou ou se não há linhas dela na tabela.
     */
    Optional<String> loadedVersion(String safra);

    /**
     * Troca tudo o que a tábua tem da safra pelas linhas recebidas, numa transação só: ou a safra inteira nova
     * entra, ou a antiga fica. Guarda também a impressão digital do arquivo ({@code version}; nula apaga a anotação). Devolve quantas janelas gravou.
     */
    long replaceSafra(String safra, String version, Iterator<MunicipalityWindow> windows);

    /**
     * Apaga, numa transação, as janelas e a impressão digital das safras de ano que saíram da seleção {@code keep}:
     * as que não estão nela e são MAIS ANTIGAS que a mais nova dela. Safra mais nova que a seleção nunca é apagada
     * (o MAPA pode renomear o recurso vigente, e a seleção acharia só as anteriores), nem "PERENE". Devolve quantas
     * janelas apagou. {@code keep} sem nenhuma safra de ano é recusado.
     */
    long removeOutdatedSafras(Collection<String> keep);
}
