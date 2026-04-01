package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto;

import java.util.List;

public record AgrofitProdutoTecnicoResult(
        String numeroRegistro,
        List<String> marcaComercial,
        String titularRegistro,
        List<String> classeCategoriaAgronomica,
        List<String> ingredienteAtivo,
        String classificacaoToxicologica,
        String classificacaoAmbiental,
        String formulacao,
        List<Documento> documentos) {

    public record Documento(String descricao, String tipoDocumento, String url) {
    }
}
