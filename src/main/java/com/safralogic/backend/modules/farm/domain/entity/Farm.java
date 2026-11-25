package com.safralogic.backend.modules.farm.domain.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.time.LocalDateTime;
import java.util.UUID;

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

    // Coordenada geográfica da sede da fazenda (WGS 84). Opcional: null significa
    // "fazenda ainda não localizada" — o módulo weather cai no geocoding por cidade.
    private Double latitude;
    private Double longitude;

    // Controla se a fazenda está ativa. Padrão: true (ativa ao criar).
    // Quando false, a fazenda é considerada "deletada" (soft delete).
    @Builder.Default
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deactivatedAt;

    /** Identificador de envio do app offline (idempotência da criação, por usuário); nulo no web. */
    private UUID clientRequestId;

    public boolean isFromProducer(Long producerId) {
        return this.producerId != null && this.producerId.equals(producerId);
    }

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
     * Define a coordenada geográfica da fazenda.
     * A faixa é invariante de domínio: vale para qualquer caminho de entrada
     * (API, facade, tools da IA), não só para o endpoint REST.
     *
     * @param latitude  latitude em graus decimais (-90..90)
     * @param longitude longitude em graus decimais (-180..180)
     * @throws IllegalArgumentException se algum valor for nulo ou fora da faixa
     */
    public void updateLocation(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            throw new IllegalArgumentException(
                    "Latitude e longitude devem ser informadas juntas.");
        }
        if (!(latitude >= -90 && latitude <= 90)) {
            throw new IllegalArgumentException(
                    "Latitude deve estar entre -90 e 90 graus.");
        }
        if (!(longitude >= -180 && longitude <= 180)) {
            throw new IllegalArgumentException(
                    "Longitude deve estar entre -180 e 180 graus.");
        }
        this.latitude = latitude;
        this.longitude = longitude;
    }

    /**
     * Indica se a fazenda tem coordenada própria.
     * Coordenada pela metade não conta — as duas precisam estar presentes.
     */
    public boolean hasLocation() {
        return latitude != null && longitude != null;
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

    /** Totalizador vindo de outro módulo, preenchido pelo adaptador depois de ler: não é coluna deste módulo. */
    public void assignFieldCount(int fieldCount) {
        this.fieldCount = fieldCount;
    }
}
