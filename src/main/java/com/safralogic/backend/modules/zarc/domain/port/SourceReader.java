package com.safralogic.backend.modules.zarc.domain.port;

import java.util.Iterator;

import com.safralogic.backend.modules.zarc.domain.model.MunicipalityWindow;

/** O arquivo de uma safra aberto pela {@link ZarcSourcePort}: as linhas, a impressão digital e a contagem. */
public interface SourceReader extends AutoCloseable {

    Iterator<MunicipalityWindow> rows();

    /** SHA-256 (hexadecimal) do arquivo baixado: a versão do conteúdo, igual quando o MAPA republica o mesmo dado. */
    String fingerprint();

    /** O que o leitor viu até agora; completo depois que {@link #rows()} acabou. */
    ReadStats stats();

    @Override
    void close();
}
