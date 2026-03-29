package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit;

import java.util.List;

public record AgrofitProdutoResult(
        String numeroRegistro,
        List<String> marcaComercial,
        String titularRegistro,
        List<String> classeCategoriaAgronomica,
        List<String> ingredienteAtivo,
        List<IndicacaoUso> indicacaoUso,
        String classificacaoToxicologica,
        String classificacaoAmbiental
) {
    public record IndicacaoUso(String cultura, List<String> pragaNomeComum) {}
}
