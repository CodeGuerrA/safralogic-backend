package com.safralogic.backend.modules.zarc.domain.model;

/**
 * Um arquivo de safra publicado pela fonte. {@code location} só a fonte entende (a URL do arquivo); a aplicação a
 * devolve intacta ao abrir. Não há versão aqui: o catálogo do MAPA republica tudo todo dia (last_modified e ETag
 * mudam sempre), então a versão é a impressão digital do conteúdo baixado, que o leitor informa.
 */
public record SourceRelease(String safra, String location) {
}
