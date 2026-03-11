# 🚀 Arquitetura de Performance - Módulo Farm

Este documento detalha as decisões técnicas e padrões de performance implementados no módulo de Fazendas (Farm) para garantir alta escalabilidade e segurança de dados.

## 1. Estratégia de Indexação
Para evitar o `Sequential Scan` (leitura completa da tabela), implementamos índices estratégicos no PostgreSQL via JPA:

*   **Índice Composto:** `idx_farms_producer_id_active`
    *   **Colunas:** `(producer_id, active)`
    *   **Objetivo:** Otimizar a busca de fazendas por produtor, garantindo que o filtro de "Soft Delete" seja processado no nível de índice (**O(log n)**).

## 2. Otimização de Queries (JPQL)
As consultas no `FarmRepository` foram desenhadas para serem leves e seguras:

*   **`countQuery` Explícito (Otimização de Paginação):**
    *   **Quando usar:** Sempre que a query principal de listagem contiver `JOIN`s ou filtros complexos.
    *   **Por que:** Por padrão, o Hibernate tenta gerar um `count` baseado na query original. Se sua query tem um `JOIN FETCH` de 5 tabelas, o `count` padrão tentará fazer esses 5 joins, o que é um desperdício imenso de CPU. Definir um `countQuery` simples (ex: `SELECT COUNT(f) FROM Farm f WHERE...`) garante que o banco apenas conte as linhas sem processar os joins.
*   **Gestão de Joins:**
    *   Deve-se evitar `JOIN FETCH` em métodos de listagem paginada (`Pageable`), pois isso pode causar o erro de "pagination in memory" do Hibernate (onde ele traz tudo para a RAM para paginar). O ideal é usar `FetchType.LAZY` e índices.
*   **Parâmetros Nomeados:** Uso de `@Param` para prevenir ataques de **SQL Injection**, tratando os valores como `PreparedStatements`.
*   **Isolamento de Dados:** Toda query de listagem obrigatoriamente filtra pelo `userId` do token JWT, garantindo que um usuário nunca acesse dados de outro.

## 3. Atributos Calculados com `@Formula`
Utilizamos a anotação `@Formula` da Hibernate para campos como `farmCount` (contagem de fazendas do produtor).

*   **Segurança contra SQL Injection:** Como a fórmula é uma String estática definida no código Java, ela **não é vulnerável** a injeções externas. Não há concatenação de inputs de usuários dentro do SQL da fórmula.
*   **Performance:** A fórmula é executada como uma subquery durante o `SELECT`. É eficiente desde que as colunas envolvidas (ex: `producer_id`, `active`) estejam indexadas.
*   **Cuidado:** Use apenas para campos de **somente leitura**.

## 4. Gestão de Carregamento (Lazy Loading)
Utilizamos carregamento preguiçoso para relações pesadas:

```java
@ManyToOne(fetch = FetchType.LAZY)
private ProducerJpaEntity producer;
```
*   **Benefício:** Ao listar fazendas, não carregamos os dados do Produtor ou dos Talhões (Fields) automaticamente, reduzindo o tráfego de rede e o consumo de memória.

## 5. Filtros Automáticos (Soft Delete)
A implementação de exclusão lógica utiliza o motor do Hibernate para transparência:

*   **`@SQLRestriction("active = true")`**: Injeta automaticamente o filtro em todas as buscas (findById, findAll, etc).
*   **Vantagem:** O desenvolvedor não precisa lembrar de adicionar `AND active = true` em cada query manual, eliminando bugs de exibição de dados deletados.

## 6. Eficiência de Paginação
O uso de `Pageable` garante a utilização nativa de `LIMIT` e `OFFSET` do banco de dados.
*   Isto é crítico para telas de listagem, garantindo que o backend responda com a mesma velocidade independentemente de existirem 100 ou 1.000.000 de registros.

---
> [!TIP]
> **Próximos Passos para Alta Escala:** Se o volume de fazendas por usuário único crescer para além de 100k registros, recomenda-se a criação de um índice dedicado para a coluna `user_id`.
