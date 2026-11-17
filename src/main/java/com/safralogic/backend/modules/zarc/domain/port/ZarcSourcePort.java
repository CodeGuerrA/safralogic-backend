package com.safralogic.backend.modules.zarc.domain.port;

import java.util.List;
import java.util.Optional;

import com.safralogic.backend.modules.zarc.domain.model.SourceRelease;

/**
 * A fonte oficial da tábua: Tábua de Risco do ZARC, dados abertos do MAPA (CC-BY), um arquivo por safra.
 */
public interface ZarcSourcePort {

    /**
     * As safras que o sistema deve manter, descobertas no catálogo pelo nome: as 2 mais novas (da mais nova para a
     * mais antiga) e, se existir, "PERENE". Falha se o catálogo está fora do ar ou não tem safra reconhecível.
     */
    List<String> discoverSafras();

    /**
     * Procura a safra ("2026/2027", ou "PERENE" para o arquivo de perenes) no catálogo, sem baixar nada. Vazio
     * quando a fonte não publica a safra.
     */
    Optional<SourceRelease> findRelease(String safra);

    /**
     * Baixa o arquivo da safra, calcula a impressão digital e o abre já filtrado nas culturas que o sistema consulta, em plantio de sequeiro ou irrigado.
     * O download termina antes de qualquer leitura (a conexão com a internet não fica presa à gravação no banco).
     * Feche o leitor: ele apaga o arquivo baixado.
     */
    SourceReader open(SourceRelease release);
}
