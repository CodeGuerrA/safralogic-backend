package com.safralogic.backend.modules.zarc.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Tabela 'zarc_planting_windows': uma linha da Tábua de Risco do ZARC (município, cultura, solo, ciclo) com os
 * 36 decêndios. A tabela é carregada em lote pelo {@code JdbcZarcWindowAdapter}; esta entidade existe para o
 * Hibernate criar a tabela e os índices, como no resto do sistema.
 *
 * {@code risks}: 36 dígitos, um por decêndio (dec1 primeiro), cada um em dezenas de por cento: 0 sem indicação,
 * 2 risco de 20%, 3 de 30% e 4 de 40%. char(36) fixo, porque a janela é sempre lida e gravada inteira.
 *
 * ÍNDICES: a consulta é sempre por município e cultura, então a chave única começa por eles (e serve de índice
 * da leitura); (uf, municipality_key) resolve o nome da cidade da fazenda no código do IBGE; (crop_code, safra) acha
 * a safra vigente da cultura; (safra) serve ao DELETE da safra na recarga e à conferência da versão carregada.
 */
@Entity
@Table(schema = "zarc", name = "zarc_planting_windows", indexes = {
        @Index(name = "idx_zarc_windows_municipality", columnList = "uf, municipality_key"),
        @Index(name = "idx_zarc_windows_crop_safra", columnList = "crop_code, safra"),
        @Index(name = "idx_zarc_windows_safra", columnList = "safra")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_zarc_windows_key", columnNames = { "ibge_code", "crop_code", "safra",
                "soil_code", "cycle_code", "management_code", "management_level" })
})
@Getter
@NoArgsConstructor
public class ZarcPlantingWindowJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "safra", nullable = false, length = 9)
    private String safra;

    @Column(name = "crop_code", nullable = false, length = 14)
    private String cropCode;

    @Column(name = "ibge_code", nullable = false)
    private Long ibgeCode;

    // char(n) pelo código de tipo, não por columnDefinition: com columnDefinition o Hibernate 7 compara VARCHAR (do
    // String) com o bpchar do banco, e o ddl-auto=update emitia um ALTER ... SET DATA TYPE inútil a cada subida, com
    // trava exclusiva nesta tabela de mais de 1 milhão de linhas (medido na cópia do banco, etapa 2 da migração).
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "uf", nullable = false, length = 2)
    private String uf;

    @Column(name = "municipality_name", nullable = false, length = 120)
    private String municipalityName;

    @Column(name = "municipality_key", nullable = false, length = 120)
    private String municipalityKey;

    @Column(name = "soil_code", nullable = false)
    private Short soilCode;

    @Column(name = "cycle_code", nullable = false)
    private Short cycleCode;

    /** Cod_Outros_Manejos: 1 sequeiro, 2 irrigado. */
    @Column(name = "management_code", nullable = false, columnDefinition = "smallint not null default 1")
    private Short managementCode;

    /**
     * Cod_NM (1 a 4); 0 quando a linha não tem nível. Zero e não nulo porque a chave única precisa tratar "sem nível"
     * como um valor (o Postgres considera nulos sempre distintos e deixaria duplicar).
     */
    @Column(name = "management_level", nullable = false, columnDefinition = "smallint not null default 0")
    private Short managementLevel;

    @Column(name = "ordinance", nullable = false, length = 100)
    private String ordinance;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "risks", nullable = false, length = 36)
    private String risks;
}
