package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDateTime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.NutrientExtractor;
import com.safralogic.backend.modules.soilanalysis.domain.enums.OrganicMatterUnit;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.model.IndexCheck;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.domain.model.OutOfRangeValue;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.converter.ConsistencyStatusConverter;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.converter.NutrientExtractorConverter;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.converter.OrganicMatterUnitConverter;
import com.safralogic.backend.shared.sync.ChangeTracked;

import jakarta.persistence.*;

import lombok.*;

/**
 * Uma profundidade de amostragem, com os teores JÁ NORMALIZADOS: cátions em
 * cmolc/dm3 e argila em %. A unidade original fica no raw_extraction da
 * análise, para auditar a conversão.
 *
 * A constraint de profundidade é a barreira de idempotência: reprocessar a
 * mesma análise atualiza a camada em vez de duplicá-la.
 */
@Entity
@Table(schema = "soilanalysis", name = "soil_analysis_layers", uniqueConstraints = @UniqueConstraint(name = "uk_soil_analysis_layer_row", columnNames = {
        "soil_analysis_id", "row_index" }), indexes = @Index(name = "idx_soil_analysis_layers_analysis_id", columnList = "soil_analysis_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SoilAnalysisLayerJpaEntity implements ChangeTracked {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "soil_analysis_id", nullable = false)
    private Long soilAnalysisId;

    /**
     * Ordem da linha no laudo. É a chave natural: laudo do Cerrado traz uma linha
     * por profundidade, laudo do Sul traz uma linha por amostra sem profundidade
     * nenhuma. A ordem sempre existe, a profundidade nem sempre.
     */
    @Column(name = "row_index", nullable = false)
    private Integer rowIndex;

    /** Identificação da amostra como o laudo imprime, quando existe. */
    @Column(name = "sample_label", length = 60)
    private String sampleLabel;

    @Column(name = "depth_from_cm")
    private Integer depthFromCm;

    @Column(name = "depth_to_cm")
    private Integer depthToCm;

    /** Talhão da amostra no laudo com várias amostras (EXT-09). */
    @Column(name = "field_id")
    private Long fieldId;

    @Column(name = "depth_from_link")
    private Boolean depthFromLink;

    @Column(name = "calcium", precision = 12, scale = 4)
    private BigDecimal calcium;

    @Column(name = "magnesium", precision = 12, scale = 4)
    private BigDecimal magnesium;

    @Column(name = "potassium", precision = 12, scale = 4)
    private BigDecimal potassium;

    @Column(name = "sodium", precision = 12, scale = 4)
    private BigDecimal sodium;

    @Column(name = "aluminum", precision = 12, scale = 4)
    private BigDecimal aluminum;

    @Column(name = "potential_acidity", precision = 12, scale = 4)
    private BigDecimal potentialAcidity;

    @Column(name = "clay_percent", precision = 6, scale = 3)
    private BigDecimal clayPercent;

    @Column(name = "ph_water", precision = 4, scale = 2)
    private BigDecimal phWater;

    /** Índice SMP, quando o laudo traz (padrão RS/SC). */
    @Column(name = "smp_index", precision = 4, scale = 2)
    private BigDecimal smpIndex;

    @Column(name = "organic_matter", precision = 8, scale = 3)
    private BigDecimal organicMatter;

    @Column(name = "phosphorus", precision = 10, scale = 3)
    private BigDecimal phosphorus;

    // EXT-07: colunas novas, anuláveis (laudos lidos antes ficam sem elas).
    @Convert(converter = NutrientExtractorConverter.class)
    @Column(name = "phosphorus_method", length = 20)
    private NutrientExtractor phosphorusMethod;

    @Convert(converter = NutrientExtractorConverter.class)
    @Column(name = "potassium_method", length = 20)
    private NutrientExtractor potassiumMethod;

    @Convert(converter = OrganicMatterUnitConverter.class)
    @Column(name = "organic_matter_unit", length = 10)
    private OrganicMatterUnit organicMatterUnit;

    @Column(name = "ph_cacl2", precision = 4, scale = 2)
    private BigDecimal phCacl2;

    @Column(name = "sulfur", precision = 10, scale = 3)
    private BigDecimal sulfur;

    @Column(name = "boron", precision = 10, scale = 3)
    private BigDecimal boron;

    @Column(name = "copper", precision = 10, scale = 3)
    private BigDecimal copper;

    @Column(name = "iron", precision = 10, scale = 3)
    private BigDecimal iron;

    @Column(name = "manganese", precision = 10, scale = 3)
    private BigDecimal manganese;

    @Column(name = "zinc", precision = 10, scale = 3)
    private BigDecimal zinc;

    @Column(name = "sand_percent", precision = 6, scale = 3)
    private BigDecimal sandPercent;

    @Column(name = "silt_percent", precision = 6, scale = 3)
    private BigDecimal siltPercent;

    // EXT-05: rastreabilidade da linha no PDF.
    @Column(name = "page_number")
    private Integer pageNumber;

    @Column(name = "source_row_label", length = 200)
    private String sourceRowLabel;

    @Convert(converter = ConsistencyStatusConverter.class)
    @Column(name = "consistency_status", length = 20)
    private ConsistencyStatus consistencyStatus;

    @Column(name = "max_divergence_pct", precision = 8, scale = 3)
    private BigDecimal maxDivergencePct;

    /**
     * Conferência por índice, com calculado × declarado. jsonb e não uma coluna
     * por campo: são quatro índices com quatro atributos cada, lidos sempre
     * juntos. Nula nas camadas extraídas antes desta conferência existir —
     * reprocessar o laudo preenche.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "index_checks")
    private List<IndexCheck> indexChecks;

    /**
     * Valores fora da faixa plausível, com a unidade que os explicaria. Lista
     * vazia quando tudo está na faixa; nula nas camadas extraídas antes desta
     * conferência existir — reprocessar o laudo preenche.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "out_of_range_values")
    private List<OutOfRangeValue> outOfRangeValues;

    /**
     * Campos corrigidos na revisão (EXT-08), com o valor que a leitura gravou: a
     * leitura original não se perde. Nula nas camadas nunca revisadas.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "edited_fields")
    private Map<EditableLayerField, BigDecimal> editedFields;

    /** Teores como o laudo imprime (número e unidade). Nula nas camadas lidas antes disso. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "readings")
    private Map<EditableLayerField, LayerReading> readings;

    /** Leitura da IA de cada campo corrigido na revisão, na unidade do laudo. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "original_readings")
    private Map<EditableLayerField, LayerReading> originalReadings;

    // Anuláveis (ddl-auto=update): camada antiga fica sem data até o preenchimento em SQL (docs/sql).
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = nowDateTime();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = nowDateTime();
    }
}
