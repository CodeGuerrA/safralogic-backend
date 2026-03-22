package com.safralogic.backend.modules.user.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;

import com.safralogic.backend.modules.user.domain.enums.UserRole;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * ENTIDADE DE DOMÍNIO: Representa um usuário no sistema.
 *
 * Esta classe é um POJO puro — sem dependências de frameworks.
 * Toda mutação de estado ocorre via métodos de negócio (ex: deactivate()),
 * nunca diretamente pelos campos.
 *
 * SOFT DELETE:
 * O campo 'active' controla se o usuário está ativo no sistema.
 * Ao invés de deletar o registro do banco, chamamos deactivate(),
 * que marca active=false. O filtro @SQLRestriction na entidade JPA
 * garante que registros inativos nunca apareçam nas queries automaticamente.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    private String username;
    private String email;
    private String keycloakId;
    private String firstName;
    private String lastName;
    private UserRole role;

    // Controla se o usuário está ativo. Padrão: true (ativo ao criar).
    // Quando false, o usuário é considerado "deletado" (soft delete).
    // @Builder.Default garante que o valor padrão true seja respeitado ao usar o
    // Builder do Lombok.
    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    /**
     * SOFT DELETE: Desativa o usuário sem remover o registro do banco.
     * Ao setar active=false, o @SQLRestriction da entidade JPA exclui
     * automaticamente este registro de todas as queries futuras.
     */
    public void deactivate() {
        this.active = false;
        this.deactivatedAt = nowDateTime();
    }

    /**
     * REATIVAÇÃO: Reativa um usuário que estava com soft delete.
     * Ao setar active=true, o registro volta a aparecer nas queries e
     * o usuário recupera o acesso.
     */
    public void reactivate() {
        this.active = true;
        this.deactivatedAt = null;
    }

    /**
     * Vincula este usuário ao provedor de identidade externo.
     * Chamado após a criação bem-sucedida no Identity Provider.
     *
     * @param keycloakId ID retornado pelo provedor de identidade
     */
    public void assignKeycloakId(String keycloakId) {
        if (keycloakId == null || keycloakId.isBlank()) {
            throw new IllegalArgumentException("keycloakId não pode ser nulo ou vazio");
        }
        this.keycloakId = keycloakId;
    }

    /**
     * Atribui ou altera o cargo do usuário localmente.
     * 
     * @param role Cargo a ser atribuído
     */
    public void updateRole(UserRole role) {
        this.role = role;
    }
}
