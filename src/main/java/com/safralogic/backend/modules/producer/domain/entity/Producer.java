package com.safralogic.backend.modules.producer.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.UUID;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * ENTIDADE DE DOMÍNIO: Representa um produtor no sistema.
 *
 * Esta classe é um POJO puro — sem dependências de frameworks.
 * Toda mutação de estado ocorre via métodos de negócio (ex: deactivate()),
 * nunca diretamente pelos campos.
 *
 * SOFT DELETE:
 * O campo 'active' controla se o produtor está ativo no sistema.
 * Ao invés de deletar o registro do banco, chamamos deactivate(),
 * que marca active=false. O filtro @SQLRestriction na entidade JPA
 * garante que registros inativos nunca apareçam nas queries automaticamente.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Producer {

    private Long id;
    private String name;
    private String email;
    private String whatsapp;
    private String document;
    private DocumentType documentType;
    private String userId;
    private Integer farmCount;

    /** Identificador de envio do app offline (idempotência da criação, por usuário); nulo no web. */
    private UUID clientRequestId;

    // Controla se o produtor está ativo. Padrão: true (ativo ao criar).
    // Quando false, o produtor é considerado "deletado" (soft delete).
    // @Builder.Default garante que o valor padrão true seja respeitado ao usar o
    // Builder do Lombok.
    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    /**
     * Atualiza os dados do produtor.
     * Toda mutação de estado ocorre via este método — nunca diretamente pelos
     * campos.
     */
    public void update(String name, String email,
            String whatsapp, String document, DocumentType documentType) {
        this.name = name;
        this.email = email;
        this.whatsapp = whatsapp;
        this.document = document;
        this.documentType = documentType;
    }

    /**
     * SOFT DELETE: Desativa o produtor sem remover o registro do banco.
     * Ao setar active=false, o @SQLRestriction da entidade JPA exclui
     * automaticamente este registro de todas as queries futuras.
     */
    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }


    /** Totalizador vindo de outro módulo, preenchido pelo adaptador depois de ler: não é coluna deste módulo. */
    public void assignFarmCount(int farmCount) {
        this.farmCount = farmCount;
    }
}
