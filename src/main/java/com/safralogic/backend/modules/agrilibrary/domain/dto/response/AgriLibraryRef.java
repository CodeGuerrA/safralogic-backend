package com.safralogic.backend.modules.agrilibrary.domain.dto.response;

/** O que quem está fora do módulo lê de um item da biblioteca: o id, o nome e o tipo (a visita mostra nome e tipo de cada item diagnóstico). */
public record AgriLibraryRef(Long id, String name, String type) {
}
