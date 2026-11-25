package com.safralogic.backend.modules.sync.infrastructure.feed;

import java.util.EnumMap;
import java.util.Map;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

/**
 * Onde cada entidade mora e como se prova que a linha é do usuário. É o ÚNICO lugar com a regra de posse
 * do feed: a consulta é nativa (o @SQLRestriction do Hibernate não vale em SQL nativo), então o filtro por
 * dono é refeito aqui, à mão, e coberto por teste de acesso cruzado de cada entidade.
 *
 * <p>Fica num arquivo só de propósito, mesmo citando tabela de vários módulos: a regra de posse espalhada
 * por dez módulos seria mais fácil de esquecer num módulo novo, e a consulta de safra, operação, visita e
 * laudo junta {@code fields} e {@code farms} de qualquer forma. O que protege contra coluna renomeada no
 * módulo dono é o SyncFeedSchemaTest, que roda a consulta de cada entidade no esquema atual.
 *
 * <p>Os trechos abaixo são constantes do código, nunca montados com texto do cliente. Tudo que vem de fora
 * (dono, cursor, limite) entra por parâmetro nomeado.
 *
 * <p>Regra de posse (a mesma dos controllers atuais): o dono é o {@code user_id} da fazenda; talhão, safra,
 * operação, visita, laudo e cálculo chegam a ela pela junção com o talhão; a camada, pelo laudo. Nunca por
 * {@code created_by} (nulo em operação antiga). Relatório é de quem o gerou ({@code generated_by}, como em
 * {@code ReportRepository.findByIdAndGeneratedBy}). Os papéis AGRONOMO e DEV não furam o filtro: nenhum
 * controller atual os trata como "ver tudo".
 *
 * <p>Esta regra tem outra escrita, em Java: {@code FieldOwnershipAdapter} (módulo de talhões), que responde pelas
 * portas do módulo de fazendas. O feed não usa a porta porque pagina por data de alteração dentro da junção; o
 * {@code FieldOwnershipRuleMatchesFeedTest} roda as duas no PostgreSQL sobre os mesmos dados e falha se divergirem.
 * Mudou a regra de posse num lado, mude no outro.
 *
 * <p>Público porque o SQL da lápide (pacote tombstone) parte da mesma regra de posse: {@link #tombstoneInsertSql()}.
 *
 * @param from        tabela alvo ({@code t}) e as junções até quem guarda o dono
 * @param ownerColumn coluna que carrega o dono
 * @param extra       condição adicional de posse (vazia na maioria)
 * @param changedAt   data da última alteração: COALESCE(updated_at, created_at), com a época como piso para
 *                    a linha antiga sem nenhuma das duas
 * @param deleted     expressão booleana de exclusão lógica
 */
public record SyncFeedSource(String from, String ownerColumn, String extra, String changedAt, String deleted) {

    private static final String EPOCH = "TIMESTAMP '1970-01-01 00:00:00'";
    private static final String UPDATED_OR_CREATED = "COALESCE(t.updated_at, t.created_at, " + EPOCH + ")";
    private static final String CREATED_ONLY = "COALESCE(t.created_at, " + EPOCH + ")";
    private static final String VIA_FIELD = " JOIN fields p ON p.id = t.field_id JOIN farms o ON o.id = p.farm_id";
    private static final String ACTIVE_FLAG = "NOT t.active";
    private static final String NEVER = "FALSE";

    private static final Map<SyncEntity, SyncFeedSource> SOURCES = new EnumMap<>(SyncEntity.class);

    static {
        SOURCES.put(SyncEntity.LIBRARY,
                new SyncFeedSource("agricultural_library t", "t.user_id", "", UPDATED_OR_CREATED, ACTIVE_FLAG));
        SOURCES.put(SyncEntity.PRODUCER,
                new SyncFeedSource("producers t", "t.user_id", "", UPDATED_OR_CREATED, ACTIVE_FLAG));
        SOURCES.put(SyncEntity.FARM,
                new SyncFeedSource("farms t", "t.user_id", "", UPDATED_OR_CREATED, ACTIVE_FLAG));
        SOURCES.put(SyncEntity.FIELD, new SyncFeedSource("fields t JOIN farms o ON o.id = t.farm_id", "o.user_id", "",
                UPDATED_OR_CREATED, ACTIVE_FLAG));
        SOURCES.put(SyncEntity.CYCLE,
                new SyncFeedSource("cycles t" + VIA_FIELD, "o.user_id", "", UPDATED_OR_CREATED, NEVER));
        SOURCES.put(SyncEntity.OPERATION,
                new SyncFeedSource("operations t" + VIA_FIELD, "o.user_id", "", UPDATED_OR_CREATED, ACTIVE_FLAG));
        SOURCES.put(SyncEntity.VISIT,
                new SyncFeedSource("visits t" + VIA_FIELD, "o.user_id", "", UPDATED_OR_CREATED, ACTIVE_FLAG));
        SOURCES.put(SyncEntity.SOIL_ANALYSIS,
                new SyncFeedSource("soil_analyses t" + VIA_FIELD, "o.user_id", "", UPDATED_OR_CREATED, NEVER));
        // A camada é do dono do laudo; se ela aponta para um talhão próprio (várias amostras num laudo), esse
        // talhão também tem de ser do mesmo dono.
        SOURCES.put(SyncEntity.SOIL_ANALYSIS_LAYER, new SyncFeedSource(
                "soil_analysis_layers t JOIN soil_analyses a ON a.id = t.soil_analysis_id"
                        + " JOIN fields p ON p.id = a.field_id JOIN farms o ON o.id = p.farm_id",
                "o.user_id",
                " AND (t.field_id IS NULL OR EXISTS (SELECT 1 FROM fields lf JOIN farms lo ON lo.id = lf.farm_id"
                        + " WHERE lf.id = t.field_id AND lo.user_id = :owner))",
                UPDATED_OR_CREATED, NEVER));
        SOURCES.put(SyncEntity.SOIL_CALCULATION,
                new SyncFeedSource("soil_calculations t" + VIA_FIELD, "o.user_id", "", CREATED_ONLY, NEVER));
        // O relatório muda de situação depois de criado (GENERATING -> READY/FAILED): a troca tem de descer.
        SOURCES.put(SyncEntity.REPORT,
                new SyncFeedSource("reports t", "t.generated_by", "", UPDATED_OR_CREATED, NEVER));
    }

    public static SyncFeedSource of(SyncEntity entity) {
        SyncFeedSource source = SOURCES.get(entity);
        if (source == null) {
            throw new IllegalStateException("Entidade de sincronização sem fonte: " + entity);
        }
        return source;
    }

    /**
     * INSERT ... SELECT que grava a lápide das linhas vivas com os ids dados, resolvendo o dono pela
     * própria linha. Parâmetros: entity, deletedAt, ids.
     */
    public String tombstoneInsertSql() {
        return "INSERT INTO sync_tombstones (entity, entity_id, owner_id, deleted_at)"
                + " SELECT CAST(:entity AS VARCHAR(40)), t.id, " + ownerColumn
                + ", CAST(:deletedAt AS TIMESTAMP)"
                + " FROM " + from
                + " WHERE t.id IN (:ids)";
    }
}
