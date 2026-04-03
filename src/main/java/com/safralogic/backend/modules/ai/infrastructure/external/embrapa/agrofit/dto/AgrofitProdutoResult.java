package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto;

import java.util.List;

public record AgrofitProdutoResult(
        String numeroRegistro,
        List<String> marcaComercial,
        String titularRegistro,
        List<String> classeCategoriaAgronomica,
        List<String> ingredienteAtivo,
        String formulacao,
        List<String> modoAcao,
        List<String> tecnicaAplicacao,
        List<IndicacaoUso> indicacaoUso,
        String classificacaoToxicologica,
        String classificacaoAmbiental,
        List<Documento> documentos) {
    public record IndicacaoUso(String cultura, String pragaNomeCientifico, List<String> pragaNomeComum) {
    }

    public record Documento(String descricao, String tipoDocumento, String url) {
    }
}
