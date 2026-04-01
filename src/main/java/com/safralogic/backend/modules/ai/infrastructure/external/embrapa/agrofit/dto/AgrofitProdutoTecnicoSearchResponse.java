package com.safralogic.backend.modules.ai.infrastructure.external.embrapa.agrofit.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AgrofitProdutoTecnicoSearchResponse(
        @JsonProperty("numero_registro") String numeroRegistro,
        @JsonProperty("marca_comercial") List<String> marcaComercial,
        @JsonProperty("titular_registro") String titularRegistro,
        @JsonProperty("classe_categoria_agronomica") List<String> classeCategoriaAgronomica,
        @JsonProperty("ingrediente_ativo") List<String> ingredienteAtivo,
        @JsonProperty("classificacao_toxicologica") String classificacaoToxicologica,
        @JsonProperty("classificacao_ambiental") String classificacaoAmbiental,
        @JsonProperty("formulacao") String formulacao,
        @JsonProperty("documento_cadastrado") List<DocumentoJson> documentoCadastrado) {

    public record DocumentoJson(
            @JsonProperty("descricao") String descricao,
            @JsonProperty("tipo_documento") String tipoDocumento,
            @JsonProperty("url") String url) {
    }
}
