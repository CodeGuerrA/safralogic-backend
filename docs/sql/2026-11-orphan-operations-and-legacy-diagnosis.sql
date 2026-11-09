-- Dados que ficaram errados antes de duas correções (09/11/2026).
--
-- 1) Operações ativas de talhão excluído. A cascata do FieldDeletedEvent buscava as operações por uma
--    junção com o talhão, e o @SQLRestriction("active = true") do talhão, já desativado, escondia todas
--    (Hibernate aplica a restrição da entidade de destino nos @ManyToOne; migration guide do hibernate-orm,
--    "Filters and SQL restrictions on to-one associations"). Excluir talhão, fazenda ou produtor deixava as
--    operações ativas, e o app as contava no Agendamento. O código foi corrigido em
--    OperationRepository.findByFieldId; aqui saem as que já tinham ficado para trás.
--    updated_at = now() põe a exclusão no feed de mudanças (COALESCE(updated_at, created_at)), para o
--    aparelho apagar a cópia local.
--
-- 2) Diagnóstico da visita com o código cru do formulário antigo. Até março de 2026 o campo era uma lista
--    (excellent, good, attention, critical; commit 2dd50fd do frontend); hoje é texto livre, e a tela e o PDF
--    mostram o que estiver gravado. Troca só o valor exatamente igual a um dos quatro códigos pelo rótulo
--    que a lista mostrava. Texto escrito à mão não é tocado.
--
-- Os dois UPDATE só travam as linhas que alteram (FOR NO KEY UPDATE; docs 16, Explicit Locking,
-- Row-Level Locks). Sem Flyway neste projeto: aplicado à mão, quando o Carlos mandar, numa transação só.
-- Conferir antes com os SELECT do fim. Reversão: não há como saber quais linhas eram de cada caso depois de
-- aplicado; guarde o resultado dos SELECT antes de rodar.

BEGIN;

UPDATE operations o
SET active = false, deactivated_at = now(), updated_at = now()
FROM fields f
WHERE f.id = o.field_id
  AND o.active = true
  AND f.active = false;

UPDATE visits
SET diagnostico = CASE diagnostico
        WHEN 'excellent' THEN 'Excelente: cultura saudável'
        WHEN 'good' THEN 'Bom: desenvolvimento adequado'
        WHEN 'attention' THEN 'Atenção: necessita monitoramento'
        WHEN 'critical' THEN 'Crítico: intervenção imediata'
    END,
    updated_at = now()
WHERE diagnostico IN ('excellent', 'good', 'attention', 'critical');

COMMIT;

-- Conferência (rodar antes e depois):
-- SELECT o.id, o.field_id, o.date, o.status FROM operations o JOIN fields f ON f.id = o.field_id
--  WHERE o.active AND NOT f.active;
-- SELECT id, diagnostico FROM visits WHERE diagnostico IN ('excellent', 'good', 'attention', 'critical');
