package com.safralogic.backend.modules.zarc.infrastructure.scheduler;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * O que o agendador do ZARC lê da configuração (prefixo {@code zarc}).
 *
 * safras: opcional. Vazia (o padrão), as safras saem do catálogo: as 2 mais novas e o arquivo de perenes, sem ninguém
 * mexer na lista. Preenchida, é a lista fixa ("2026/2027"; "PERENE" é o arquivo de perenes, onde está o café) e vale
 * como seleção também para a limpeza das safras antigas.
 * importEnabled: liga a importação agendada. Desligada por padrão porque cada safra tem cerca de 250 MB;
 * enquanto não rodar, a janela responde SOURCE_NOT_LOADED. importOnStartupIfEmpty: carrega ao subir, se a tabela
 * estiver vazia. O agendamento semanal vem da propriedade zarc.import-cron (padrão: domingo, 3h), lida só pelo
 * agendador.
 */
@ConfigurationProperties(prefix = "zarc")
public record ZarcImportProperties(
        List<String> safras,
        @DefaultValue("false") boolean importEnabled,
        @DefaultValue("false") boolean importOnStartupIfEmpty) {

    public ZarcImportProperties {
        safras = safras == null ? List.of() : safras.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).toList();
    }
}
