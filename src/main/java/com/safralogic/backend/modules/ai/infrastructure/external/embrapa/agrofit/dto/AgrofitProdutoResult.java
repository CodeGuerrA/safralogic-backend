package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto;

import java.util.List;

public record AgrofitProdutoResult(
        String numeroRegistro,
        List<String> marcaComercial,
        String titularRegistro,
        List<String> classeCategoriaAgronomica,
        List<String> ingredienteAtivo,
        List<IndicacaoUso> indicacaoUso,
        String classificacaoToxicologica,
        String classificacaoAmbiental,
        List<Documento> documentos) {
    public record IndicacaoUso(String cultura, List<String> pragaNomeComum) {
    }

    public record Documento(String descricao, String tipoDocumento, String url) {
    }
}
