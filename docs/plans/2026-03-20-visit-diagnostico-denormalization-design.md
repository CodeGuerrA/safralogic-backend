# Design: Desnormalizar DiagnosticoItem (remover enriquecimento do mapper)

**Data:** 2026-03-20
**Motivacao:** Mapper nao deve buscar dados — so mapeia campos. O enriquecimento de `nome`/`tipo` via `FindAgriLibraryPort` no `VisitApiMapper` viola esse principio.

## Decisao

Gravar `nome` e `tipo` direto no `VisitDiagnosticItem` no momento da criacao. O frontend ja possui esses dados da busca por nome no catalogo (`GET /api/v1/agricultural-libraries?name=X`), entao envia tudo junto ao criar/atualizar a visita.

## Fluxo

```
Frontend busca por nome → GET /agricultural-libraries?name=X → [{id, name, type}, ...]
Frontend escolhe item  → tem id, name, type
Frontend cria visita   → envia {agrilibraryId, nivel, nome, tipo}
Backend grava tudo     → sem lookup
Resposta da visita     → mapper so copia campos
```

## Alteracoes

### 1. `DiagnosticoItemRequest` (API request DTO)
Adicionar campos `nome` e `tipo`:
```java
public record DiagnosticoItemRequest(
    @NotNull Long agrilibraryId,
    @NotNull SeverityLevel nivel,
    @NotNull String nome,
    String tipo
)
```

### 2. `VisitDiagnosticItem` (dominio)
Adicionar `nome` e `tipo`:
```java
public class VisitDiagnosticItem {
    Long id;
    Long agrilibraryId;
    SeverityLevel nivel;
    String nome;
    String tipo;
}
```

### 3. `VisitDiagnosticItemJpaEntity` (infra)
Adicionar colunas `nome` e `tipo`:
```java
@Column(name = "nome", nullable = false)
private String nome;

@Column(name = "tipo", length = 20)
private String tipo;
```

### 4. `VisitApiMapper` (API mapper)
- Remover dependencia `FindAgriLibraryPort`
- Remover metodos `mapItems()` e `toItemResponse()`
- Mapeamento direto campo-a-campo via MapStruct

### 5. `VisitController`
Atualizar mapeamento do request para incluir `nome` e `tipo` no `DiagnosticoItem` domain DTO.

### 6. `VisitPersistenceMapper` (infra mapper)
Nenhuma mudanca — MapStruct ja mapeia por nome, `nome` e `tipo` serao mapeados automaticamente.

### 7. Migration SQL
```sql
ALTER TABLE visit_diagnostic_items ADD COLUMN nome VARCHAR(255) NOT NULL DEFAULT '';
ALTER TABLE visit_diagnostic_items ADD COLUMN tipo VARCHAR(20);
```

## O que NAO muda
- `DiagnosticoItemResponse` — ja tem `nome` e `tipo`
- Endpoint de busca `GET /agricultural-libraries` — ja existe
- Nenhum endpoint novo

## Trade-off
- **Pro:** Mapper puro, zero queries na camada de mapeamento, resposta mais rapida
- **Con:** Dados duplicados (nome/tipo ficam no item e na library). Se o nome mudar no catalogo, visitas antigas mantem o nome da epoca — que e o comportamento correto (registro historico)
