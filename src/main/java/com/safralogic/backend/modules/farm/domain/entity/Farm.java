package com.safralogic.backend.modules.farm.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * ENTIDADE DE DOMÍNIO: Representa uma fazenda no sistema.
 *
 * Esta classe é um POJO puro — sem dependências de frameworks.
 * Uma fazenda pertence a exatamente um produtor (producerId).
 * Toda mutação de estado ocorre via métodos de negócio.
 *
 * SOFT DELETE:
 * O campo 'active' controla se a fazenda está ativa no sistema.
 * A visibilidade da fazenda também depende do status do produtor associado:
 * se o produtor estiver inativo, a fazenda não será visível.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Farm {

    private Long id;
    private String name;
    private String city;
    private String state;
    private Long producerId;
    private String userId;
    private Integer fieldCount;

    // Controla se a fazenda está ativa. Padrão: true (ativa ao criar).
    // Quando false, a fazenda é considerada "deletada" (soft delete).
    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    /**
     * Atualiza os dados da fazenda.
     * Toda mutação de estado ocorre via este método — nunca diretamente pelos
     * campos.
     *
     * @param name  novo nome
     * @param city  nova cidade
     * @param state novo estado (UF)
     */
    public void update(String name, String city, String state) {
        this.name = name;
        this.city = city;
        this.state = state;
    }

    /**
     * SOFT DELETE: Desativa a fazenda sem remover o registro do banco.
     * Ao setar active=false, a @SQLRestriction da entidade JPA exclui
     * automaticamente este registro de todas as queries futuras.
     */
    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }
}
